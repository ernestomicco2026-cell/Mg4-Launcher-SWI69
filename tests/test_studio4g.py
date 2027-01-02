# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
"""1.0.5 (studio dei dati 4G): protezione dei log, contatori, e nel codice nessun comando vietato verso la T-Box."""
import os
import re
import unittest

from javarun import SRC, run

P = os.path.join(SRC, "com", "mg4", "launcher")


def files():
    for d, _, fs in os.walk(SRC):
        for f in fs:
            if f.endswith(".java"):
                p = os.path.join(d, f)
                with open(p, encoding="utf-8") as h:
                    yield os.path.relpath(p, P), h.read()


def code(text):
    """Il codice senza commenti e con le scritte svuotate."""
    return re.sub(r'"(?:\\.|[^"\\\n])*"|/\*.*?\*/|//[^\n]*', lambda m: '""' if m.group(0)[0] == '"' else " ", text, flags=re.S)


class Studio4gTest(unittest.TestCase):
    def test_regole(self):
        p = "com/mg4/launcher/svc/"
        rc, out = run([p + n + ".java" for n in ("LogShield", "DataStudyRule", "StudyCheck")], "com.mg4.launcher.svc.StudyCheck")
        print(out)
        self.assertEqual(rc, 0, out)
        self.assertIn("TUTTE OK", out)

    def test_codice_ripulito(self):
        """La prova qui sotto deve davvero vedere una chiamata e ignorare commenti e scritte."""
        self.assertIn("isAgree(1)", code('x.isAgree(1); // isAgree(2)'))
        self.assertNotIn("isAgree", code('/* isAgree(1) */ String s = "isAgree(\\"3\\")";'))

    def test_comandi_vietati(self):
        """Nomi e codici che cambiano lo stato della T-Box o leggono dati riservati: mai chiamati."""
        names = ("switchAPN2 apnAllowedRequest isAgree resetTbox setEnv setVIN setSN setModemLog getIMSI queryCurIMSI queryAllInfo "
                 "queryTboxDetailInfo queryCurBSInfo getAesKey decryptMessage aesClipe getSubscriberId getSimSerialNumber getImei "
                 "getDeviceId getLine1Number getMacAddress getHostAddress getLinkAddresses").split()
        for f, t in files():
            c = code(t)
            for n in names:
                self.assertNotRegex(c, r"\b" + n + r"\s*\(", f)
            for lib in ("libtbox_jni", "com.yfve.tbox", "com.saicvehicleservice"):
                self.assertNotIn('"' + lib, t, f)
            # i dati mobili di Android: solo il tasto della tendina che c'è già (NetToggles), mai lo studio
            if not f.endswith("NetToggles.java"):
                self.assertNotRegex(c, r"\bsetDataEnabled\s*\(", f)

    def test_tbox_una_sola_strada(self):
        """ITboxService: fuori da DataStudy solo la tabella delle letture (3, 4, 8, 9); dentro solo read(), che controlla."""
        for f, t in files():
            if f.endswith("DataStudy.java"):
                c = code(t)
                self.assertEqual(len(re.findall(r"\bRpc\.", c)), 1)
                self.assertNotIn("transact", c)
                body = c[c.index("static Integer read("):]
                self.assertLess(body.index("DataStudyRule.allowed(code)"), body.index("Rpc."))
                used = set(re.findall(r"(?<!Integer )\bread\(b, ([^)]+)\)", c))
                self.assertEqual(used, {"DataStudyRule.TB_READY", "DataStudyRule.TB_CONNECTED", "DataStudyRule.TB_CSQ", "DataStudyRule.TB_WAN"})
            elif f.endswith("GetterTable.java"):
                self.assertEqual(set(re.findall(r'"tbox\.ITboxService", "(\d+)"', t)), {"3", "4", "8", "9"})
            else:
                self.assertNotIn("ITboxService", code(t) + "".join(re.findall(r'"[^"\n]*ITboxService[^"\n]*"', t)), f)

    def test_logcat_filtrato(self):
        """logcat: solo il processo del launcher (--pid), il buffer dei crash o il tag RadioFix (patch della radio)."""
        seen = 0
        for f, t in files():
            for m in re.finditer(r'new String\[\]\{\s*"logcat"(.*?)\}\)', t, re.S):
                seen += 1
                a = m.group(1)
                self.assertTrue('"--pid=" + android.os.Process.myPid()' in a or '"-b", "crash"' in a or '"-s", "RadioFix:*"' in a, f + a)
            self.assertEqual(len(re.findall(r'"logcat"|"/system/bin/logcat"', t)), len(re.findall(r'new String\[\]\{\s*"logcat"', t)), f)
        self.assertEqual(seen, 3)

    def test_uscite_protette(self):
        """Tutto quello che esce passa da LogShield, tramite Diag."""
        d = dict(files())[os.path.join("svc", "Diag.java")]
        u = dict(files())[os.path.join("svc", "LogUploader.java")]
        build = d[d.index("public static String buildLog("):]
        self.assertIn("LogShield.clean(sb.toString(), n)", build[:build.index("\n    }")])
        self.assertIn("outgoing(dump())", d)
        put = u[u.index("private int put(String path, byte[] data)"):]
        self.assertLess(put.index("Diag.outgoing("), put.index("openConnection()"))
        for f, t in files():
            if not f.endswith(("LogShield.java", "Diag.java")):
                self.assertNotIn("LogShield.", code(t), f)


if __name__ == "__main__":
    unittest.main()
