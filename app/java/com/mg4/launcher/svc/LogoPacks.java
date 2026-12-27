// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.os.Environment;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Pacchetti dei loghi radio per paese (loghi/&lt;CC&gt;.zip + loghi/indice.json del repository).
 * <ul>
 *   <li>si scaricano appena c'è rete per i paesi scelti (automatico = paese del sistema), si controlla lo SHA-256,
 *   si estraggono nella memoria dell'app e restano per sempre: poi funzionano senza rete;</li>
 *   <li>gli aggiornamenti si controllano al massimo una volta alla settimana, oppure con "Aggiorna";</li>
 *   <li>da chiavetta: MG4Launcher/loghi/&lt;CC&gt;.zip si installa senza internet (dopo conferma).</li>
 * </ul>
 * Ogni pacchetto contiene un file per stazione (nome normalizzato, .webp o .png) e alias.txt (nome trasmesso = file).
 */
public final class LogoPacks {
    /** Indirizzo dei pacchetti: le altre versioni del launcher cambiano solo questa riga. */
    public static final String BASE_URL = "https://raw.githubusercontent.com/ernestomicco2026-cell/Mg4-Launcher-SWI69/main/loghi/";
    public static final String AUTO = "auto";
    private static final long WEEK_MS = 7L * 24 * 3600 * 1000;
    private static final long RETRY_MS = 30 * 60_000L;
    private static final String PREFS = "loghi_pacchetti";

    /** Paesi disponibili (1.0.2: elenco in CountryRule). */
    public static final String[] COUNTRIES = CountryRule.COUNTRIES;

    static char rdsDigit(String cc) {
        return CountryRule.rdsDigit(cc);
    }

    static List<String> rdsCandidates(char digit) {
        return CountryRule.rdsCandidates(digit);
    }

    private static boolean known(String cc) {
        return CountryRule.known(cc);
    }

    public interface Listener {
        void changed();
    }

    /** Pacchetto installato. */
    public static final class Pack {
        public String cc;
        public int version;
        public long size;
        public int logos;
        public String source = "";
        final Map<String, File> files = new HashMap<>();
        final Map<String, String> alias = new HashMap<>();
    }

    private static volatile LogoPacks instance;

    public static synchronized LogoPacks get(Context c) {
        if (instance == null) instance = new LogoPacks(c.getApplicationContext());
        return instance;
    }

    private final Context ctx;
    /** 0.6.3 (SWI68 1.3.3): MG4/loghi (cartella comune con MG4 Radio) se usabile, altrimenti la memoria privata come prima. */
    private volatile File root;
    private volatile boolean shared;
    private final File privateRoot;
    private final SharedPreferences sp;
    private final Handler bg;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final List<Listener> listeners = new ArrayList<>();
    private volatile Map<String, Pack> packs = new HashMap<>();
    private volatile String status = "";
    private volatile boolean busy;
    private long nextTry;
    /** Zip trovati su chiavetta e non ancora proposti (percorso + dimensione + data). */
    private final Set<String> offered = new LinkedHashSet<>();

    private LogoPacks(Context c) {
        ctx = c;
        privateRoot = new File(c.getFilesDir(), "pacchetti-loghi");
        root = privateRoot;
        //noinspection ResultOfMethodCallIgnored
        root.mkdirs();
        sp = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        HandlerThread th = new HandlerThread("mg4-logo-packs");
        th.start();
        bg = new Handler(th.getLooper());
        bg.post(this::setupRoot);
        bg.post(this::loadAll);
    }

    // ---- 0.6.3 = SWI68 1.3.3 (blocco 1): cartella comune MG4/loghi -----------------------------------------

    /** Cartella dei pacchetti: comune se si può (con lo spostamento una tantum), altrimenti privata. Thread bg. */
    void setupRoot() {
        if (!SharedMg4.usable(ctx)) {
            root = privateRoot;
            shared = false;
            Diag.put("radio.condivisa.loghi", "memoria privata del launcher (cartella comune non usabile: " + SharedMg4.lastCheck() + ")");
            return;
        }
        File dst = SharedMg4.logos();
        //noinspection ResultOfMethodCallIgnored
        dst.mkdirs();
        if (!sp.getBoolean("spostamento133", false)) {
            if (!moveToShared(dst)) {
                root = privateRoot;   // si riprova al prossimo avvio; intanto si legge la copia privata
                shared = false;
                return;
            }
            sp.edit().putBoolean("spostamento133", true).apply();
        }
        root = dst;
        shared = true;
        Diag.put("radio.condivisa.loghi", "cartella comune " + dst.getPath());
    }

    /**
     * Spostamento una tantum dei pacchetti già scaricati (memoria privata, pacchetti-loghi/) nella cartella comune.
     * Se la cartella ha già un pacchetto dello stesso paese (scritto da MG4 Radio) con versione uguale o più nuova, si
     * tiene quello. Poi la copia privata si toglie. Log radio.condivisa.spostamento.
     */
    private boolean moveToShared(File dst) {
        File[] dirs = privateRoot.listFiles();
        StringBuilder copied = new StringBuilder(), kept = new StringBuilder(), errors = new StringBuilder();
        int nCopied = 0, nKept = 0, nErr = 0, files = 0;
        if (dirs != null) for (File d : dirs) {
            if (!d.isDirectory() || d.getName().length() != 2) continue;
            String cc = d.getName();
            try {
                JSONObject have = SharedMg4.indexEntry(cc);
                int privVer = sp.getInt("ver_" + cc, 0);
                if (new File(dst, cc).isDirectory() && (have == null || have.optInt("versione", 0) >= privVer)) {
                    kept.append(kept.length() == 0 ? "" : ", ").append(cc);
                    nKept++;
                } else {
                    final File src = d;
                    int n = SharedMg4.locked(() -> {
                        int k = SharedMg4.copyDir(src, dst, cc);
                        SharedMg4.putIndex(cc, new JSONObject().put("versione", privVer).put("sha256", sp.getString("sha_" + cc, ""))
                                .put("fonte", sp.getString("src_" + cc, "")));
                        return k;
                    });
                    files += n;
                    copied.append(copied.length() == 0 ? "" : ", ").append(cc);
                    nCopied++;
                }
            } catch (Exception e) {
                nErr++;
                errors.append(errors.length() == 0 ? "" : ", ").append(cc).append(' ').append(e.getClass().getSimpleName());
            }
        }
        if (nErr == 0 && dirs != null) for (File d : dirs) if (d.isDirectory() && d.getName().length() == 2) deleteTree(d);
        SharedMg4.noteMove("loghi", nErr == 0
                ? "fatto: " + nCopied + " pacchetti copiati" + (nCopied > 0 ? " (" + copied + ", " + files + " file)" : "")
                        + " · " + nKept + " già presenti nella cartella comune" + (nKept > 0 ? " (" + kept + ")" : "") + " · memoria privata liberata"
                : "non finito: " + nErr + " errori (" + errors + ") · copiati " + nCopied + " · si riprova al prossimo avvio");
        return nErr == 0;
    }

    /** SHA-256, versione e fonte del pacchetto: dall'indice comune (anche se scritto da MG4 Radio), altrimenti dal launcher. */
    private String metaSha(String cc) {
        JSONObject e = shared ? SharedMg4.indexEntry(cc) : null;
        return e != null && e.has("sha256") ? e.optString("sha256", "") : sp.getString("sha_" + cc, "");
    }

    private int metaVer(String cc) {
        JSONObject e = shared ? SharedMg4.indexEntry(cc) : null;
        return e != null && e.has("versione") ? e.optInt("versione", 0) : sp.getInt("ver_" + cc, 0);
    }

    private String metaSrc(String cc) {
        JSONObject e = shared ? SharedMg4.indexEntry(cc) : null;
        return e != null && e.has("fonte") ? e.optString("fonte", "") : sp.getString("src_" + cc, "");
    }

    /** Pacchetto installato: estrazione, sostituzione e indice insieme, con il blocco della cartella comune. */
    private int installWithMeta(String cc, byte[] zip, String sha, int ver, String src) throws Exception {
        sp.edit().putString("sha_" + cc, sha).putInt("ver_" + cc, ver).putString("src_" + cc, src).apply();
        if (!shared) return install(cc, zip);
        return SharedMg4.locked(() -> {
            int n = install(cc, zip);
            SharedMg4.putIndex(cc, new JSONObject().put("versione", ver).put("sha256", sha).put("fonte", src));
            return n;
        });
    }

    private void removePack(String cc) {
        try {
            if (shared) SharedMg4.locked(() -> {
                deleteTree(new File(root, cc));
                SharedMg4.putIndex(cc, null);
                return null;
            });
            else deleteTree(new File(root, cc));
        } catch (Exception e) {
            Diag.error("loghi.eliminato", cc + ": " + e.getClass().getSimpleName());
        }
        sp.edit().remove("sha_" + cc).remove("ver_" + cc).remove("src_" + cc).apply();
    }

    /** Cartella dei pacchetti in uso (per la diagnostica e le prove). */
    public File folder() {
        return root;
    }

    public boolean isShared() {
        return shared;
    }

    public void addListener(Listener l) {
        synchronized (listeners) {
            listeners.add(l);
        }
    }

    public void removeListener(Listener l) {
        synchronized (listeners) {
            listeners.remove(l);
        }
    }

    private void notifyChanged() {
        main.post(() -> {
            List<Listener> copy;
            synchronized (listeners) {
                copy = new ArrayList<>(listeners);
            }
            for (Listener l : copy) l.changed();
        });
    }

    // ---- scelta del paese ------------------------------------------------------------------

    /** "auto" oppure codici separati da virgola (es. "IT,FR"). */
    public String choice() {
        return sp.getString("paesi", AUTO);
    }

    public void setChoice(String v) {
        sp.edit().putString("paesi", v == null || v.isEmpty() ? AUTO : v).apply();
        com.mg4.launcher.ui.Festive.countryChanged();
        Diag.put("loghi.paesi", v);
        refresh(true);
    }

    // ---- paese automatico ------------------------------------------------------------------
    //
    // Il firmware MG usa regioni della lingua che non corrispondono al paese (auto italiane "it-CH", francesi "fr-BE"),
    // quindi l'ordine è: fuso orario del sistema → lingua del launcher → regione della lingua di sistema.
    // Le stazioni DAB (identificativo del servizio: paese RDS nei 4 bit alti, ECC se presente) confermano la scelta,
    // oppure la correggono quando il fuso non indica un paese dei pacchetti.

    /** Dati RDS raccolti dalle stazioni DAB (identificativi distinti -> cifra/ECC). */
    private final Map<Long, String> rdsSeen = new HashMap<>();
    private volatile CountryRule.AutoInfo lastAuto;
    private volatile String lastAutoDiag = "";

    /** Paese automatico (compatibilità: senza dati RDS). */
    /** 1.0.2: istanza già creata (o null), senza crearla. */
    public static LogoPacks peek() {
        return instance;
    }

    public static String autoCountry(String launcherLang) {
        LogoPacks p = instance;
        return p != null ? p.auto(launcherLang).country : resolve(launcherLang, (char) 0, null, 0).country;
    }

    private CountryRule.AutoInfo auto(String launcherLang) {
        char digit = 0;
        String exact = null;
        int services;
        synchronized (rdsSeen) {
            services = rdsSeen.size();
            if (services == 0) {
                // ultimo dato RDS sicuro delle accensioni precedenti
                String saved = sp.getString("rds_dato", "");
                if (saved.length() >= 1) {
                    digit = saved.charAt(0);
                    exact = saved.length() >= 4 ? saved.substring(2) : null;
                    services = sp.getInt("rds_servizi", 0);
                }
            } else {
                Map<Character, Integer> count = new HashMap<>();
                Map<Character, String> ex = new HashMap<>();
                for (String v : rdsSeen.values()) {
                    char d = v.charAt(0);
                    count.put(d, count.containsKey(d) ? count.get(d) + 1 : 1);
                    if (v.length() >= 4) ex.put(d, v.substring(2));
                }
                int best = 0;
                for (Map.Entry<Character, Integer> e : count.entrySet()) if (e.getValue() > best) {
                    best = e.getValue();
                    digit = e.getKey();
                }
                // dato sicuro: almeno 3 servizi e 3 su 4 con la stessa cifra
                if (best < 3 || best * 4 < services * 3) digit = 0;
                exact = digit == 0 ? null : ex.get(digit);
                if (digit != 0) {
                    String v = digit + (exact == null ? "" : ":" + exact);
                    if (!v.equals(sp.getString("rds_dato", "")) || sp.getInt("rds_servizi", 0) != services)
                        sp.edit().putString("rds_dato", v).putInt("rds_servizi", services).apply();
                }
            }
        }
        CountryRule.AutoInfo a = resolve(launcherLang, digit, exact, services);
        lastAuto = a;
        String d = a.describe();
        if (!d.equals(lastAutoDiag)) {
            lastAutoDiag = d;
            Diag.put("loghi.paeseAuto", d);
        }
        return a;
    }

    /** Scelta (0.4.0): le fonti si leggono qui, la regola è in CountryRule (1.0.2, senza Android, provata). */
    static CountryRule.AutoInfo resolve(String launcherLang, char digit, String exact, int services) {
        String tzId = "";
        try {
            java.util.TimeZone z = java.util.TimeZone.getDefault();
            tzId = z == null ? "" : z.getID();
        } catch (Throwable ignored) {
        }
        String lang = launcherLang == null ? "" : launcherLang;
        if (lang.isEmpty() || lang.equals("auto")) lang = Locale.getDefault().getLanguage();
        String tag = "", regionCc = "";
        try {
            Locale sys;
            try {
                sys = android.content.res.Resources.getSystem().getConfiguration().getLocales().get(0);
            } catch (Throwable e) {
                sys = Locale.getDefault();
            }
            tag = sys.toLanguageTag();
            regionCc = sys.getCountry() == null ? "" : sys.getCountry();
        } catch (Throwable ignored) {
        }
        return CountryRule.decide(lang, tzId, tag, regionCc, digit, exact, services);
    }

    /**
     * Stazioni DAB trovate dalla radio: dall'identificativo del servizio si ricava il paese RDS
     * (4 bit alti dei 16 bit; con 32 bit c'è anche l'ECC). Le FM si scrivono solo nella diagnostica.
     */
    public static void noteStations(int band, List<MediaClient.Station> list) {
        LogoPacks p = instance;
        if (p == null || list == null || list.isEmpty()) return;
        if (band == MediaClient.BAND_FM) {
            StringBuilder sb = new StringBuilder();
            for (MediaClient.Station st : list) {
                if (st.sid <= 0) continue;
                if (sb.length() > 120) { sb.append('…'); break; }
                sb.append(sb.length() == 0 ? "" : " ").append(Long.toHexString(st.sid).toUpperCase(Locale.ROOT));
            }
            Diag.put("loghi.rdsFM", sb.length() == 0 ? "nessun codice" : sb.toString());
            return;
        }
        if (band != MediaClient.BAND_DAB) return;
        boolean changed = false;
        synchronized (p.rdsSeen) {
            for (MediaClient.Station st : list) {
                long sid = st.sid;
                if (sid <= 0 || p.rdsSeen.containsKey(sid)) continue;
                String v;
                if (sid > 0xFFFFL) {
                    // servizio a 32 bit: ECC (8 bit) + cifra del paese (4 bit) + numero
                    int ecc = (int) ((sid >> 24) & 0xFF);
                    char d = Character.toUpperCase(Character.forDigit((int) ((sid >> 20) & 0xF), 16));
                    String cc = CountryRule.rdsCountry(String.format(Locale.US, "%02X:%c", ecc, d));
                    v = d + (cc == null ? "" : ":" + cc);
                } else {
                    v = String.valueOf(Character.toUpperCase(Character.forDigit((int) ((sid >> 12) & 0xF), 16)));
                }
                if (v.charAt(0) == '0') continue;
                p.rdsSeen.put(sid, v);
                changed = true;
            }
        }
        if (changed) {
            String before = p.lastAuto == null ? "" : p.lastAuto.country;
            CountryRule.AutoInfo a = p.auto(com.mg4.launcher.L.locale().getLanguage());
            if (AUTO.equals(p.choice()) && !a.country.equals(before)) {
                Diag.put("loghi.paesi", AUTO + " → [" + a.country + "]");
                p.refresh(false);
            }
        }
    }

    public List<String> chosen() {
        String v = choice();
        List<String> out = new ArrayList<>();
        if (AUTO.equals(v)) {
            out.add(auto(com.mg4.launcher.L.locale().getLanguage()).country);
        } else {
            for (String s : v.split(",")) if (s.trim().length() == 2) out.add(s.trim().toUpperCase(Locale.ROOT));
        }
        return out;
    }

    public static String countryName(String cc) {
        String n = new Locale("", cc).getDisplayCountry(com.mg4.launcher.L.locale());
        return n == null || n.isEmpty() || n.equals(cc) ? cc : n;
    }

    // ---- stato -----------------------------------------------------------------------------

    public Map<String, Pack> installed() {
        return packs;
    }

    public String status() {
        return status;
    }

    public boolean isBusy() {
        return busy;
    }

    // ---- ricerca dei loghi -----------------------------------------------------------------

    /** File del logo per il nome normalizzato (anche tramite alias), nei pacchetti dei paesi scelti per primi. */
    public File find(String norm) {
        return find(norm, null);
    }

    /** 1.0.2 aggiunta J: raw = nome trasmesso (per i confini di parola dell'inizio parola); null = niente inizio parola. */
    public File find(String norm, String raw) {
        lastHow = "";
        if (norm == null || norm.isEmpty()) return null;
        Map<String, Pack> p = packs;
        List<String> order = new ArrayList<>(chosen());
        for (String cc : p.keySet()) if (!order.contains(cc)) order.add(cc);
        // 1.0.2 (punto 1a): regole in LogoMatch: nome esatto e alias in tutti i pacchetti, inizio del nome solo nei
        // paesi scelti
        for (String cc : order) {
            Pack pk = p.get(cc);
            if (pk == null) continue;
            String k = LogoMatch.exact(pk.files, pk.alias, norm);
            if (k != null) {
                lastHow = k.equals(norm) || k.equals("radio" + norm) || ("radio" + k).equals(norm) ? "esatto" : "alias";
                return pk.files.get(k);
            }
        }
        if (raw == null) return null;
        // inizio parola: un solo candidato in TUTTI i paesi scelti, altrimenti nessun logo
        File found = null;
        int n = 0;
        for (String cc : chosen()) {
            Pack pk = p.get(cc);
            if (pk == null) continue;
            for (String k : LogoMatch.prefixCandidates(pk.files.keySet(), norm, raw)) {
                n++;
                found = pk.files.get(k);
            }
        }
        if (n == 1) {
            lastHow = "inizio parola";
            return found;
        }
        return null;
    }

    /** Come è stato trovato l'ultimo logo (esatto, alias, inizio parola), per verifica.loghi. Solo dal thread dei loghi. */
    private volatile String lastHow = "";

    public String lastHow() {
        return lastHow;
    }

    // ---- caricamento -----------------------------------------------------------------------

    private void loadAll() {
        Map<String, Pack> out = new HashMap<>();
        File[] dirs = root.listFiles();
        if (dirs != null) for (File d : dirs) {
            if (!d.isDirectory() || d.getName().length() != 2) continue;
            Pack p = load(d);
            if (p != null) out.put(p.cc, p);
        }
        packs = out;
        report();
        notifyChanged();
    }

    private Pack load(File d) {
        Pack p = new Pack();
        p.cc = d.getName();
        File[] fs = d.listFiles();
        if (fs == null) return null;
        long size = 0;
        for (File f : fs) {
            String n = f.getName();
            size += f.length();
            int dot = n.lastIndexOf('.');
            if (dot <= 0) continue;
            String ext = n.substring(dot + 1).toLowerCase(Locale.ROOT);
            if (ext.equals("webp") || ext.equals("png") || ext.equals("jpg")) p.files.put(n.substring(0, dot), f);
        }
        File al = new File(d, "alias.txt");
        if (al.exists()) {
            try (InputStream in = new FileInputStream(al)) {
                for (String line : new String(readAll(in), "UTF-8").split("\n")) {
                    line = line.trim();
                    int eq = line.indexOf('=');
                    if (line.isEmpty() || line.startsWith("#") || eq <= 0) continue;
                    p.alias.put(StationLogos.norm(line.substring(0, eq)), StationLogos.norm(line.substring(eq + 1)));
                }
            } catch (Exception ignored) {
            }
        }
        if (p.files.isEmpty()) return null;
        p.logos = p.files.size();
        p.size = size;
        p.version = metaVer(p.cc);
        p.source = metaSrc(p.cc);
        return p;
    }

    private void report() {
        StringBuilder sb = new StringBuilder();
        for (Pack p : packs.values()) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(p.cc).append(" v").append(p.version).append(' ').append(p.logos).append(" loghi ")
                    .append(String.format(Locale.US, "%.1f MB", p.size / 1048576f))
                    .append(p.source.isEmpty() ? "" : " (" + p.source + ")");
        }
        Diag.put("loghi.paesi", choice() + " → " + chosen());
        CountryRule.AutoInfo a = auto(com.mg4.launcher.L.locale().getLanguage());
        if (!AUTO.equals(choice())) Diag.put("loghi.paeseAuto", a.describe() + " · non usato: paesi scelti a mano");
        Diag.put("loghi.pacchetti", sb.length() == 0 ? "nessuno" : sb.toString());
        lastPacks = sb.length() == 0 ? "nessuno" : sb.toString();
    }

    private volatile String lastPacks = "nessuno";

    /** 1.0.2 (punto 1e): pacchetti installati con versione e alias, per verifica.loghi. */
    public String installedSummary() {
        StringBuilder sb = new StringBuilder();
        for (Pack p : packs.values()) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(p.cc).append(" v").append(p.version).append(" (").append(p.logos).append(" loghi, ").append(p.alias.size()).append(" alias)");
        }
        return sb.length() == 0 ? lastPacks : sb.toString();
    }

    // ---- download --------------------------------------------------------------------------

    /** Controllo dei pacchetti: subito se manca un paese scelto, altrimenti al massimo una volta alla settimana. */
    public void refresh(boolean force) {
        // 1.0.2 aggiunta J: «Aggiorna» dell'utente svuota anche la cache dei loghi (abbinamenti salvati e loghi online)
        if (force) {
            Runnable r = onForced;
            if (r != null) r.run();
        }
        bg.post(() -> check(force));
    }

    private volatile Runnable onForced;

    /** StationLogos: cosa fare quando l'utente chiede di riscaricare. */
    public void setOnForcedRefresh(Runnable r) {
        onForced = r;
    }

    /** Da chiamare ogni tanto (es. ogni minuto): scarica quando la rete arriva. */
    public void tick() {
        bg.post(() -> {
            boolean missing = false;
            for (String cc : chosen()) if (!packs.containsKey(cc)) missing = true;
            long last = sp.getLong("controllo", 0);
            if ((missing || System.currentTimeMillis() - last > WEEK_MS) && System.currentTimeMillis() >= nextTry) check(false);
        });
    }

    private void check(boolean force) {
        if (busy) return;
        if (!online() || (!force && !Offline.canTry())) {
            setStatus("offline");
            return;
        }
        busy = true;
        notifyChanged();
        try {
            JSONObject idx = new JSONObject(new String(fetch(BASE_URL + "indice.json", 1_000_000), "UTF-8"));
            JSONArray arr = idx.getJSONArray("paesi");
            Map<String, JSONObject> byCc = new HashMap<>();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                byCc.put(o.getString("codice"), o);
            }
            StringBuilder res = new StringBuilder();
            boolean waiting = false;
            for (String cc : chosen()) {
                JSONObject o = byCc.get(cc);
                if (o == null) {
                    res.append(cc).append(": nessun pacchetto; ");
                    continue;
                }
                Pack cur = packs.get(cc);
                String sha = o.optString("sha256", "");
                if (!force && cur != null && sha.equals(metaSha(cc))) {
                    res.append(cc).append(": aggiornato; ");
                    continue;
                }
                if (cur != null && sha.equals(metaSha(cc))) {
                    res.append(cc).append(": già all'ultima versione; ");
                    continue;
                }
                // 0.6.2 (SWI68 1.3.2): in Wi-Fi subito; con i dati dell'auto si chiede prima (col peso del pacchetto); lo
                // scaricamento interrotto riprende da dove era
                String key = "loghi " + cc;
                File part = new File(ctx.getCacheDir(), "loghi-" + cc + ".zip.part");
                long size = o.optLong("dimensione", -1);
                long left = size > 0 && part.isFile() ? Math.max(0, size - part.length()) : size;
                if (!NetGate.allowed(ctx, key, com.mg4.launcher.L.f(com.mg4.launcher.R.string.net_what_logos, countryName(cc)), left, false,
                        force, () -> refresh(true))) {
                    res.append(cc).append(": in attesa (").append(Diag.value("aggiornamenti.rete")).append("); ");
                    waiting = true;
                    continue;
                }
                byte[] zip;
                try {
                    if (size > 40_000_000) throw new IllegalStateException("troppo grande");
                    NetGate.fetchResume(BASE_URL + o.optString("file", cc + ".zip"), part, size, "MG4Launcher/1.0", 20000);
                    zip = readFile(part, 40_000_000);
                    //noinspection ResultOfMethodCallIgnored
                    part.delete();
                } finally {
                    NetGate.done(key);
                }
                String got = sha256(zip);
                if (!got.equalsIgnoreCase(sha)) {
                    res.append(cc).append(": hash diverso, scartato; ");
                    Diag.error("loghi.download", cc + " hash " + got + " invece di " + sha);
                    continue;
                }
                // 0.6.3 (SWI68 1.3.3): SHA-256 già verificato qui sopra; sostituzione e indice comune insieme
                int n = installWithMeta(cc, zip, sha, o.optInt("versione", 1), "internet");
                res.append(cc).append(": scaricato (").append(n).append(" loghi); ");
            }
            sp.edit().putLong("controllo", System.currentTimeMillis()).apply();
            Diag.put("loghi.download", res.toString().trim());
            migrate083();
            setStatus("ok");
            // 0.6.2 (SWI68 1.3.2): pacchetto in attesa del Wi-Fi o della scelta: niente indice riletto ogni minuto con i dati
            // (riparte da solo col Wi-Fi o dopo "Scarica ora"); un nuovo giro al massimo ogni 30 minuti
            nextTry = waiting ? System.currentTimeMillis() + 30 * 60_000L : 0;
            Offline.ok();
        } catch (Exception e) {
            nextTry = System.currentTimeMillis() + RETRY_MS;
            if (Offline.failed("pacchetti loghi", e)) {
                // 0.4.0: senza rete una riga sola (rete.offline), non un errore per tentativo
                nextTry = Math.max(System.currentTimeMillis() + Offline.waitMs(), System.currentTimeMillis() + 60_000L);
                setStatus("offline");
            } else {
                Diag.error("loghi.download", e.toString());
                setStatus("error");
            }
        } finally {
            busy = false;
            loadAll();
        }
    }

    /**
     * 0.8.3, una volta sola: chi era su "Automatico" aveva il pacchetto del paese sbagliato (regione del firmware, es. CH
     * per le auto italiane). Appena c'è quello giusto, si tolgono gli altri pacchetti scaricati in automatico.
     * Chi ha scelto i paesi a mano non viene toccato.
     */
    private void migrate083() {
        if (sp.getBoolean("migrazione083", false)) return;
        if (!AUTO.equals(choice())) {
            sp.edit().putBoolean("migrazione083", true).apply();
            return;
        }
        List<String> ch = chosen();
        for (String cc : ch) if (!new File(root, cc).isDirectory()) return;   // prima deve esserci quello giusto
        StringBuilder gone = new StringBuilder();
        for (String cc : new ArrayList<>(packs.keySet())) {
            if (ch.contains(cc) || !"internet".equals(metaSrc(cc))) continue;
            removePack(cc);
            gone.append(gone.length() == 0 ? "" : ", ").append(cc);
        }
        sp.edit().putBoolean("migrazione083", true).apply();
        Diag.put("loghi.migrazione", gone.length() == 0 ? "niente da cambiare (" + ch + ")" : "tolto " + gone + ", ora " + ch);
    }

    private void setStatus(String s) {
        status = s;
        notifyChanged();
    }

    /** Estrae lo zip in una cartella nuova e poi la sostituisce a quella vecchia (mai a metà). */
    private int install(String cc, byte[] zip) throws Exception {
        File tmp = new File(root, "." + cc + ".tmp-launcher");
        deleteTree(tmp);
        //noinspection ResultOfMethodCallIgnored
        tmp.mkdirs();
        int n = 0;
        try (ZipInputStream z = new ZipInputStream(new java.io.ByteArrayInputStream(zip))) {
            ZipEntry e;
            byte[] buf = new byte[16384];
            while ((e = z.getNextEntry()) != null) {
                if (e.isDirectory()) continue;
                String name = new File(e.getName()).getName();   // niente percorsi dentro lo zip
                String low = name.toLowerCase(Locale.ROOT);
                boolean img = low.endsWith(".webp") || low.endsWith(".png") || low.endsWith(".jpg");
                if (!img && !low.equals("alias.txt")) continue;
                try (FileOutputStream o = new FileOutputStream(new File(tmp, name))) {
                    int r;
                    long total = 0;
                    while ((r = z.read(buf)) > 0) {
                        total += r;
                        if (total > 2_000_000) throw new IllegalStateException("file troppo grande: " + name);
                        o.write(buf, 0, r);
                    }
                }
                if (img) n++;
            }
        }
        if (n == 0) {
            deleteTree(tmp);
            throw new IllegalStateException("nessun logo nello zip");
        }
        File dst = new File(root, cc);
        deleteTree(dst);
        if (!tmp.renameTo(dst)) throw new IllegalStateException("rinomina non riuscita");
        return n;
    }

    public void delete(String cc) {
        bg.post(() -> {
            removePack(cc);
            Diag.put("loghi.eliminato", cc);
            loadAll();
        });
    }

    // ---- chiavetta USB ---------------------------------------------------------------------

    /** Zip dei pacchetti trovati su memoria o chiavetta (MG4Launcher/loghi/CC.zip), non ancora proposti. */
    public List<File> usbPacksToOffer() {
        List<File> out = new ArrayList<>();
        List<File> dirs = new ArrayList<>();
        dirs.add(new File(Environment.getExternalStorageDirectory(), StationLogos.USER_FOLDER));
        File[] vols = new File("/storage").listFiles();
        if (vols != null) for (File v : vols) {
            if (v.getName().equals("emulated") || v.getName().equals("self")) continue;
            dirs.add(new File(v, StationLogos.USER_FOLDER));
        }
        for (File d : dirs) {
            File[] fs = d.listFiles();
            if (fs == null) continue;
            for (File f : fs) {
                String n = f.getName();
                if (!n.toLowerCase(Locale.ROOT).endsWith(".zip") || n.length() != 6) continue;
                String id = f.getPath() + ":" + f.length() + ":" + f.lastModified();
                if (sp.getBoolean("usb_" + id, false)) continue;
                synchronized (offered) {
                    if (!offered.add(id)) continue;
                }
                out.add(f);
            }
        }
        return out;
    }

    /** Installa (o rifiuta, install = false) lo zip trovato su chiavetta; non verrà più proposto. */
    public void installUsb(File f, boolean install) {
        String id = f.getPath() + ":" + f.length() + ":" + f.lastModified();
        sp.edit().putBoolean("usb_" + id, true).apply();
        if (!install) return;
        bg.post(() -> {
            String cc = f.getName().substring(0, 2).toUpperCase(Locale.ROOT);
            try (InputStream in = new FileInputStream(f)) {
                byte[] zip = readAll(in);
                int n = installWithMeta(cc, zip, sha256(zip), sp.getInt("ver_" + cc, 0), "chiavetta");
                Diag.put("loghi.chiavetta", cc + ": installato (" + n + " loghi) da " + f.getPath());
            } catch (Exception e) {
                Diag.error("loghi.chiavetta", cc + ": " + e);
            }
            loadAll();
        });
    }

    // ---- utilità ---------------------------------------------------------------------------

    private boolean online() {
        try {
            ConnectivityManager cm = (ConnectivityManager) ctx.getSystemService(Context.CONNECTIVITY_SERVICE);
            @SuppressWarnings("deprecation")
            NetworkInfo ni = cm == null ? null : cm.getActiveNetworkInfo();
            return ni != null && ni.isConnected();
        } catch (Throwable e) {
            return true;
        }
    }

    private static void deleteTree(File f) {
        if (!f.exists()) return;
        File[] fs = f.listFiles();
        if (fs != null) for (File x : fs) deleteTree(x);
        //noinspection ResultOfMethodCallIgnored
        f.delete();
    }

    static String sha256(byte[] b) throws Exception {
        byte[] d = MessageDigest.getInstance("SHA-256").digest(b);
        StringBuilder sb = new StringBuilder();
        for (byte x : d) sb.append(String.format(Locale.US, "%02x", x));
        return sb.toString();
    }

    private static byte[] readAll(InputStream in) throws Exception {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[16384];
        int n;
        while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
        return bo.toByteArray();
    }

    /** 0.6.2 (SWI68 1.3.2): file scaricato con ripresa → byte (al massimo maxBytes). */
    private static byte[] readFile(File f, int maxBytes) throws Exception {
        if (f.length() > maxBytes) throw new IllegalStateException("troppo grande");
        try (InputStream in = new java.io.FileInputStream(f)) {
            ByteArrayOutputStream bo = new ByteArrayOutputStream((int) f.length());
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            return bo.toByteArray();
        }
    }

    private static byte[] fetch(String url, int maxBytes) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(10000);
        c.setReadTimeout(20000);
        c.setRequestProperty("User-Agent", "MG4Launcher/1.0");
        c.setRequestProperty("Cache-Control", "no-cache");
        try {
            int code = c.getResponseCode();
            if (code != 200) throw new java.io.IOException("HTTP " + code + " " + url);
            try (InputStream in = c.getInputStream()) {
                ByteArrayOutputStream bo = new ByteArrayOutputStream();
                byte[] buf = new byte[16384];
                int n, total = 0;
                while ((n = in.read(buf)) > 0) {
                    total += n;
                    if (total > maxBytes) throw new IllegalStateException("troppo grande");
                    bo.write(buf, 0, n);
                }
                return bo.toByteArray();
            }
        } finally {
            c.disconnect();
        }
    }
}
