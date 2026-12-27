// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** 1.0.2: paese della Festa del Paese (CountryRule), abbinamento dei loghi (LogoMatch, anche con il PT.zip vero), valori di abbaglianti e cartelli (LightSignRule). */
public final class V102SvcCheck {
    private static int errors;

    private static void eq(String what, Object got, Object want) {
        boolean ok = want == null ? got == null : want.equals(got);
        if (!ok) errors++;
        System.out.println((ok ? "ok   " : "NO   ") + what + (ok ? "" : ": " + got + " invece di " + want));
    }

    public static void main(String[] a) throws Exception {
        // --- punto 2: paese ---
        CountryRule.AutoInfo it = CountryRule.decide("it", "Europe/Rome", "it-CH", "CH", (char) 0, null, 0);
        eq("it-CH + Europe/Rome + it → IT (non CH)", it.country, "IT");
        eq("motivo: fuso", it.reason, "fuso");
        eq("festa senza scelta a mano → paese automatico", CountryRule.festa("auto", it.country)[0], "IT");
        eq("festa con scelta loghi «FR» → FR", CountryRule.festa("FR", it.country)[0], "FR");
        eq("festa con scelta «PT,ES» → il primo, PT", CountryRule.festa("PT,ES", "IT")[0], "PT");
        eq("festa: fonte a mano", CountryRule.festa("FR", "IT")[1], "scelta dei loghi a mano");
        eq("it + IT d'accordo → IT", CountryRule.decide("it", "Europe/London", "it-IT", "IT", (char) 0, null, 0).country, "IT");
        eq("en-GB non conta come accordo: vince il fuso (Berlino → DE)", CountryRule.decide("en", "Europe/Berlin", "en-GB", "GB", (char) 0, null, 0).country, "DE");
        eq("RDS esatto vince su tutto", CountryRule.decide("it", "Europe/Rome", "it-CH", "CH", '5', "IT", 5).country, "IT");

        // --- punto 1: abbinamento ---
        Map<String, Object> files = new HashMap<>();
        for (String f : new String[]{"radiocomercial", "radioobservador", "rfm", "rtl1025", "radio10", "beatfm"}) files.put(f, f);
        Map<String, String> alias = new HashMap<>();
        alias.put("obsrvdor", "radioobservador");
        eq("esatto", LogoMatch.exact(files, alias, "rfm"), "rfm");
        eq("con o senza «radio»: comercial → radiocomercial", LogoMatch.exact(files, alias, "comercial"), "radiocomercial");
        eq("alias: obsrvdor → radioobservador", LogoMatch.exact(files, alias, "obsrvdor"), "radioobservador");
        eq("sola frequenza: niente", LogoMatch.exact(files, alias, "fm9260"), null);
        eq("sola frequenza riconosciuta", LogoMatch.onlyFrequency("fm10780"), true);
        eq("«m80» non è una frequenza", LogoMatch.onlyFrequency("m80"), false);
        eq("nessuna somiglianza «furba»: comrcial senza alias → niente", LogoMatch.exact(files, new HashMap<>(), "comrcial"), null);
        // 1.0.2 aggiunta J: almeno 4 caratteri, confine di parola del nome trasmesso, un solo candidato
        eq("inizio parola: «RTL 102.5 Traffic» → rtl1025", LogoMatch.prefix(files.keySet(), "rtl1025traffic", "RTL 102.5 Traffic"), "rtl1025");
        eq("inizio parola mai a metà parola: «Radio101» ≠ radio10", LogoMatch.prefix(files.keySet(), "radio101", "Radio101"), null);
        eq("inizio parola: file sotto 4 caratteri non vale", LogoMatch.prefix(Arrays.asList("rfm"), "rfmportugal", "RFM Portugal"), null);
        eq("inizio parola: «Beat FM Lisboa» → beatfm", LogoMatch.prefix(files.keySet(), "beatfmlisboa", "Beat FM Lisboa"), "beatfm");
        eq("«90s90s» senza confine di parola: nessun logo", LogoMatch.prefix(Arrays.asList("90s90"), "90s90s", "90s90s"), null);
        eq("due candidati: nessun logo", LogoMatch.prefix(Arrays.asList("antenne", "antennebayern"), "antennebayernchillout", "Antenne Bayern Chillout"), null);
        eq("un solo candidato al confine: antennebayern", LogoMatch.prefix(Arrays.asList("antennebay", "antennebayern"), "antennebayernchillout", "Antenne Bayern Chillout"), "antennebayern");

        // PT.zip vero: alias corretti e niente più beatfm sbagliati
        String root = System.getenv("MG4_ROOT");
        Map<String, Object> pf = new HashMap<>();
        Map<String, String> pa = new HashMap<>();
        try (ZipFile z = new ZipFile(new File(root, "loghi/PT.zip"))) {
            for (java.util.Enumeration<? extends ZipEntry> e = z.entries(); e.hasMoreElements(); ) {
                String n = e.nextElement().getName();
                if (n.endsWith(".webp") || n.endsWith(".png")) pf.put(n.substring(0, n.lastIndexOf('.')), n);
            }
            try (BufferedReader r = new BufferedReader(new InputStreamReader(z.getInputStream(z.getEntry("alias.txt")), StandardCharsets.UTF_8))) {
                for (String l; (l = r.readLine()) != null; ) {
                    l = l.trim();
                    int eqi = l.indexOf('=');
                    if (l.isEmpty() || l.startsWith("#") || eqi <= 0) continue;
                    pa.put(LogoMatch.norm(l.substring(0, eqi)), LogoMatch.norm(l.substring(eqi + 1)));
                }
            }
        }
        eq("PT: «OBSRVDOR» → radioobservador", LogoMatch.exact(pf, pa, LogoMatch.norm("OBSRVDOR")), "radioobservador");
        eq("PT: «COMRCIAL» → radiocomercial", LogoMatch.exact(pf, pa, LogoMatch.norm("COMRCIAL")), "radiocomercial");
        eq("PT: «RUM» → Universitária do Minho", LogoMatch.exact(pf, pa, LogoMatch.norm("RUM")), "radiouniversitariauminho");
        eq("PT: «RFM» esatto", LogoMatch.exact(pf, pa, LogoMatch.norm("RFM")), "rfm");
        eq("PT: «Antena 3» non va più a Beat FM", LogoMatch.exact(pf, pa, LogoMatch.norm("Antena 3")), null);
        eq("PT: «Antena 1 Main» non va più a Beat FM", LogoMatch.exact(pf, pa, LogoMatch.norm("Antena 1 Main")), null);
        eq("PT: nessun alias verso beatfm", pa.containsValue("beatfm"), false);
        int missing = 0;
        for (String v : pa.values()) if (!pf.containsKey(v)) missing++;
        eq("PT: ogni alias punta a un file che c'è", missing, 0);

        // --- punto 6: valori ---
        eq("abbaglianti: 1 acceso", LightSignRule.ihcOn(1), 1);
        eq("abbaglianti: 0 spento", LightSignRule.ihcOn(0), 0);
        eq("abbaglianti: 2 non valido", LightSignRule.ihcOn(2), -1);
        eq("cartelli modello 69: 0 = acceso", LightSignRule.signsOn(69, 0), 1);
        eq("cartelli modello 69: 1 = spento", LightSignRule.signsOn(69, 1), 0);
        eq("cartelli modello 83: 1 = acceso", LightSignRule.signsOn(83, 1), 1);
        eq("cartelli modello non letto: non valido", LightSignRule.signsOn(Integer.MIN_VALUE, 0), -1);
        eq("comando cartelli modello 69 per accendere: 0", LightSignRule.signsCommand(69, true), 0);
        eq("comando cartelli modello 86 per spegnere: 1", LightSignRule.signsCommand(86, false), 1);
        eq("comando cartelli modello 83 per accendere: 1", LightSignRule.signsCommand(83, true), 1);
        eq("modello 69: lettura e comando d'accordo", LightSignRule.signsOn(69, LightSignRule.signsCommand(69, true)), 1);
        if (errors == 0) System.out.println("TUTTE OK");
        System.exit(errors == 0 ? 0 : 1);
    }
}
