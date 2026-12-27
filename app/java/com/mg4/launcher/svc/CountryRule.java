// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 1.0.2: regola del paese automatico (spostata da LogoPacks, senza Android, provata in tests/test_v102.py) e paese della
 * «Festa del Paese», che segue la stessa scelta dei loghi radio (punto 2). Le fonti (fuso, lingua, regione, RDS) le legge
 * LogoPacks.
 */
public final class CountryRule {
    private CountryRule() {
    }

    /** Lingua del launcher -> paese, quando il sistema non indica la regione. */
    private static final Map<String, String> LANG_COUNTRY = new HashMap<>();

    static {
        String[][] m = {{"it", "IT"}, {"en", "GB"}, {"es", "ES"}, {"de", "DE"}, {"pt", "PT"}, {"fr", "FR"}, {"tr", "TR"}, {"pl", "PL"}};
        for (String[] x : m) LANG_COUNTRY.put(x[0], x[1]);
    }

    /** Paesi disponibili (stesso elenco dei pacchetti; i nomi si prendono dal sistema nella lingua del launcher). */
    public static final String[] COUNTRIES = {"AD", "AL", "AT", "AX", "BA", "BE", "BG", "BY", "CH", "CY", "CZ", "DE", "DK",
            "EE", "ES", "FI", "FO", "FR", "GB", "GI", "GR", "HR", "HU", "IE", "IM", "IS", "IT", "LI", "LT", "LU", "LV", "MC",
            "MD", "ME", "MK", "MT", "NL", "NO", "PL", "PT", "RO", "RS", "RU", "SE", "SI", "SK", "SM", "TR", "UA", "VA", "XK",
            // 0.9.6: Australia e Sud America
            "AU", "AR", "BO", "BR", "CL", "CO", "EC", "GY", "PY", "PE", "SR", "UY", "VE"};

    /** Fuso orario del sistema -> paese (tutti i paesi dei pacchetti; il Kosovo usa Europe/Belgrade). */
    private static final Map<String, String> TZ_COUNTRY = new HashMap<>();

    static {
        String[][] tz = {
                {"AD", "Europe/Andorra"}, {"AL", "Europe/Tirane"}, {"AT", "Europe/Vienna"}, {"AX", "Europe/Mariehamn"},
                {"BA", "Europe/Sarajevo"}, {"BE", "Europe/Brussels"}, {"BG", "Europe/Sofia"}, {"BY", "Europe/Minsk"},
                {"CH", "Europe/Zurich"}, {"CY", "Asia/Nicosia", "Asia/Famagusta", "Europe/Nicosia"},
                {"CZ", "Europe/Prague"}, {"DE", "Europe/Berlin", "Europe/Busingen"}, {"DK", "Europe/Copenhagen"},
                {"EE", "Europe/Tallinn"}, {"ES", "Europe/Madrid", "Africa/Ceuta", "Atlantic/Canary"},
                {"FI", "Europe/Helsinki"}, {"FO", "Atlantic/Faroe", "Atlantic/Faeroe"}, {"FR", "Europe/Paris"},
                {"GB", "Europe/London", "Europe/Belfast", "GB", "GB-Eire"}, {"GI", "Europe/Gibraltar"},
                {"GR", "Europe/Athens"}, {"HR", "Europe/Zagreb"}, {"HU", "Europe/Budapest"},
                {"IE", "Europe/Dublin", "Eire"}, {"IM", "Europe/Isle_of_Man"}, {"IS", "Atlantic/Reykjavik", "Iceland"},
                {"IT", "Europe/Rome"}, {"LI", "Europe/Vaduz"}, {"LT", "Europe/Vilnius"}, {"LU", "Europe/Luxembourg"},
                {"LV", "Europe/Riga"}, {"MC", "Europe/Monaco"}, {"MD", "Europe/Chisinau", "Europe/Tiraspol"},
                {"ME", "Europe/Podgorica"}, {"MK", "Europe/Skopje"}, {"MT", "Europe/Malta"},
                {"NL", "Europe/Amsterdam"}, {"NO", "Europe/Oslo", "Arctic/Longyearbyen", "Atlantic/Jan_Mayen"},
                {"PL", "Europe/Warsaw", "Poland"}, {"PT", "Europe/Lisbon", "Atlantic/Madeira", "Atlantic/Azores", "Portugal"},
                {"RO", "Europe/Bucharest"}, {"RS", "Europe/Belgrade"},
                {"RU", "Europe/Moscow", "W-SU", "Europe/Kaliningrad", "Europe/Samara", "Europe/Volgograd", "Europe/Saratov",
                        "Europe/Ulyanovsk", "Europe/Astrakhan", "Europe/Kirov", "Asia/Yekaterinburg", "Asia/Omsk",
                        "Asia/Novosibirsk", "Asia/Krasnoyarsk", "Asia/Irkutsk", "Asia/Vladivostok"},
                {"SE", "Europe/Stockholm"}, {"SI", "Europe/Ljubljana"}, {"SK", "Europe/Bratislava"},
                {"SM", "Europe/San_Marino"}, {"TR", "Europe/Istanbul", "Asia/Istanbul", "Turkey"},
                {"UA", "Europe/Kiev", "Europe/Kyiv", "Europe/Uzhgorod", "Europe/Zaporozhye"}, {"VA", "Europe/Vatican"},
                // 0.9.6: Australia e Sud America
                {"AU", "Australia/Sydney", "Australia/Melbourne", "Australia/Brisbane", "Australia/Adelaide", "Australia/Perth",
                        "Australia/Hobart", "Australia/Darwin", "Australia/Canberra", "Australia/ACT", "Australia/NSW",
                        "Australia/Victoria", "Australia/Queensland", "Australia/West", "Australia/South", "Australia/North",
                        "Australia/Tasmania", "Australia/Lord_Howe", "Australia/Broken_Hill", "Australia/Lindeman", "Australia/Eucla"},
                {"AR", "America/Argentina/Buenos_Aires", "America/Buenos_Aires", "America/Argentina/Cordoba", "America/Cordoba",
                        "America/Argentina/Mendoza", "America/Mendoza", "America/Argentina/Salta", "America/Argentina/Jujuy",
                        "America/Argentina/Tucuman", "America/Argentina/Catamarca", "America/Argentina/La_Rioja",
                        "America/Argentina/San_Juan", "America/Argentina/San_Luis", "America/Argentina/Rio_Gallegos",
                        "America/Argentina/Ushuaia"},
                {"BO", "America/La_Paz"},
                {"BR", "America/Sao_Paulo", "Brazil/East", "America/Rio_Branco", "America/Manaus", "America/Belem",
                        "America/Fortaleza", "America/Recife", "America/Bahia", "America/Cuiaba", "America/Campo_Grande",
                        "America/Porto_Velho", "America/Boa_Vista", "America/Araguaina", "America/Maceio", "America/Santarem",
                        "America/Noronha", "America/Eirunepe"},
                {"CL", "America/Santiago", "Chile/Continental", "America/Punta_Arenas", "Pacific/Easter"},
                {"CO", "America/Bogota"}, {"EC", "America/Guayaquil", "Pacific/Galapagos"}, {"GY", "America/Guyana"},
                {"PY", "America/Asuncion"}, {"PE", "America/Lima"}, {"SR", "America/Paramaribo"},
                {"UY", "America/Montevideo"}, {"VE", "America/Caracas"}};
        for (String[] r : tz) for (int i = 1; i < r.length; i++) TZ_COUNTRY.put(r[i], r[0]);
    }

    /** Paese RDS/DAB: chiave "ECC:cifra" (es. "E0:5" = Italia), per i paesi dei pacchetti. */
    private static final Map<String, String> RDS_COUNTRY = new HashMap<>();

    static {
        String[] m = {
                "E0:1=DE", "E0:3=AD", "E0:5=IT", "E0:6=BE", "E0:7=RU", "E0:9=AL", "E0:A=AT", "E0:B=HU", "E0:C=MT", "E0:D=DE",
                "E1:1=GR", "E1:2=CY", "E1:3=SM", "E1:4=CH", "E1:6=FI", "E1:7=LU", "E1:8=BG", "E1:9=DK", "E1:A=GI", "E1:C=GB",
                "E1:E=RO", "E1:F=FR",
                "E2:2=CZ", "E2:3=PL", "E2:4=VA", "E2:5=SK", "E2:9=LI", "E2:A=IS", "E2:B=MC", "E2:C=LT", "E2:D=RS", "E2:E=ES",
                "E2:F=NO",
                "E3:1=ME", "E3:2=IE", "E3:3=TR", "E3:4=MK", "E3:8=NL", "E3:9=LV", "E3:C=HR", "E3:E=SE", "E3:F=BY",
                "E4:1=MD", "E4:2=EE", "E4:6=UA", "E4:7=XK", "E4:8=PT", "E4:9=SI", "E4:F=BA"};
        for (String s : m) RDS_COUNTRY.put(s.substring(0, 4), s.substring(5));
    }

    /** Cifra del paese RDS di un paese (i territori usano quella del paese a cui appartengono le stazioni). */
    public static char rdsDigit(String cc) {
        if ("AX".equals(cc)) cc = "FI";
        else if ("FO".equals(cc)) cc = "DK";
        else if ("IM".equals(cc)) cc = "GB";
        for (Map.Entry<String, String> e : RDS_COUNTRY.entrySet()) if (e.getValue().equals(cc)) return e.getKey().charAt(3);
        return 0;
    }

    /** Paesi dei pacchetti con quella cifra RDS. */
    public static List<String> rdsCandidates(char digit) {
        List<String> out = new ArrayList<>();
        for (Map.Entry<String, String> e : RDS_COUNTRY.entrySet())
            if (e.getKey().charAt(3) == digit && !out.contains(e.getValue())) out.add(e.getValue());
        java.util.Collections.sort(out);
        return out;
    }

    public static boolean known(String cc) {
        return cc != null && Arrays.asList(COUNTRIES).contains(cc);
    }

    /** Fonti del paese automatico, per la scelta e la diagnostica. */
    public static final class AutoInfo {
        public String tz = "", tzCountry, lang = "", langCountry, region = "", regionCountry;
        /** RDS: cifra più frequente (0 = nessun dato), paese esatto se c'è l'ECC, numero di servizi. */
        public char rdsDigit;
        public String rdsExact;
        public int rdsServices;
        public String country, reason, rdsNote = "";

        public String describe() {
            StringBuilder sb = new StringBuilder();
            sb.append("fuso ").append(tz.isEmpty() ? "?" : tz).append(" → ").append(tzCountry == null ? "—" : tzCountry);
            sb.append(" · lingua ").append(lang.isEmpty() ? "?" : lang).append(" → ").append(langCountry == null ? "—" : langCountry);
            sb.append(" · regione ").append(region.isEmpty() ? "?" : region).append(" → ").append(regionCountry == null ? "—" : regionCountry);
            sb.append(" · RDS ");
            if (rdsDigit == 0) sb.append("nessun dato");
            else {
                sb.append(rdsDigit).append(" (").append(rdsExact != null ? rdsExact : String.join("/", rdsCandidates(rdsDigit)))
                        .append(", ").append(rdsServices).append(" servizi DAB)");
            }
            sb.append(" ⇒ ").append(country).append(" (").append(reason).append(rdsNote.isEmpty() ? "" : ", " + rdsNote).append(')');
            return sb.toString();
        }
    }

    /** Paese RDS per la chiave "ECC:cifra" (es. "E0:5" → IT), o null. */
    public static String rdsCountry(String key) {
        return RDS_COUNTRY.get(key);
    }

    /** Paese automatico dalle fonti già lette (stesso ordine di sempre: RDS → lingua e regione → fuso → regione → lingua). */
    public static AutoInfo decide(String lang, String tzId, String regionTag, String regionCountry, char digit, String exact, int services) {
        AutoInfo a = new AutoInfo();
        a.tz = tzId == null ? "" : tzId;
        a.tzCountry = TZ_COUNTRY.get(a.tz);
        a.lang = lang == null ? "" : lang;
        a.langCountry = LANG_COUNTRY.get(a.lang);
        a.region = regionTag == null ? "" : regionTag;
        String c = regionCountry == null ? "" : regionCountry.toUpperCase(Locale.ROOT);
        a.regionCountry = known(c) ? c : null;
        a.rdsDigit = digit;
        a.rdsExact = exact;
        a.rdsServices = services;

        // 0.4.0: il fuso orario delle auto non è affidabile (auto italiane o spagnole con Europe/London o Europe/Paris).
        // Ordine: 1) RDS/DAB  2) lingua e regione d'accordo (es. it + IT)  3) fuso  4) regione da sola.
        // (La lingua da sola resta come ultima riserva prima del predefinito.)
        // L'inglese (en-GB) è la lingua di partenza del firmware anche fuori dal Regno Unito (Australia, Germania,
        // Francia nei log): "en + GB" non dice nulla sul paese e non conta come accordo.
        String agree = known(a.langCountry) && a.langCountry.equals(a.regionCountry) && !"en".equals(a.lang)
                ? a.langCountry : null;
        if (digit != 0) {
            List<String> cand = exact != null ? java.util.Collections.singletonList(exact) : rdsCandidates(digit);
            String pick = null;
            if (cand.size() == 1) pick = cand.get(0);
            else {
                // stessa cifra RDS per più paesi: decide l'altra fonte che RDS conferma, nello stesso ordine
                for (String s : new String[]{agree, a.tzCountry, a.regionCountry, a.langCountry})
                    if (s != null && cand.contains(s)) { pick = s; break; }
            }
            if (known(pick)) {
                a.country = pick;
                a.reason = "RDS";
                a.rdsNote = exact != null ? "ECC esatto" : cand.size() == 1 ? "cifra RDS" : "cifra RDS confermata da un'altra fonte";
                return a;
            }
            a.rdsNote = "RDS ambiguo (" + String.join("/", cand) + ")";
        }
        if (agree != null) {
            a.country = agree;
            a.reason = "lingua e regione";
        } else if (known(a.tzCountry)) {
            a.country = a.tzCountry;
            a.reason = "fuso";
        } else if (a.regionCountry != null) {
            a.country = a.regionCountry;
            a.reason = "regione";
        } else if (known(a.langCountry)) {
            a.country = a.langCountry;
            a.reason = "lingua";
        } else {
            a.country = "IT";
            a.reason = "predefinito";
        }
        return a;
    }

    /**
     * 1.0.2 (punto 2): paese della «Festa del Paese»: il primo paese scelto a mano per i loghi, altrimenti il paese
     * automatico dei loghi (mai la sola regione di sistema: le auto «it-CH» davano la Svizzera). {codice, fonte}.
     */
    public static String[] festa(String choice, String autoCountry) {
        if (choice != null && !choice.trim().isEmpty() && !"auto".equals(choice.trim())) {
            for (String c : choice.split(",")) {
                String cc = c.trim().toUpperCase(Locale.ROOT);
                if (cc.length() == 2) return new String[]{cc, "scelta dei loghi a mano"};
            }
        }
        return new String[]{autoCountry == null ? "" : autoCountry, "paese automatico dei loghi"};
    }
}
