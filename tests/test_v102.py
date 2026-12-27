# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
"""1.0.2: paese della Festa del Paese, abbinamento dei loghi (anche PT.zip vero), luci sulla figura, abbaglianti e cartelli."""
import os
import unittest

from javarun import run, ROOT


class V102Test(unittest.TestCase):
    def test_svc(self):
        os.environ["MG4_ROOT"] = ROOT
        p = "com/mg4/launcher/svc/"
        code, out = run([p + "CountryRule.java", p + "LogoMatch.java", p + "LightSignRule.java", p + "V102SvcCheck.java"], "com.mg4.launcher.svc.V102SvcCheck")
        print(out)
        self.assertEqual(code, 0, out)
        self.assertIn("TUTTE OK", out)

    def test_aggiunta(self):
        p = "com/mg4/launcher/svc/"
        code, out = run([p + n + ".java" for n in ("AirCycle", "FavCycle", "OfficinaRule", "RetroLogic", "TyreTempRule", "FrozenRule", "HomeRule", "HoldKey", "V102AggiuntaCheck")]
                        + ["com/mg4/launcher/ui/BrakeRule.java"],
                        "com.mg4.launcher.svc.V102AggiuntaCheck")
        print(out)
        self.assertEqual(code, 0, out)
        self.assertIn("TUTTE OK", out)

    def test_figura(self):
        p = "com/mg4/launcher/ui/"
        code, out = run([p + "FigureRule.java", p + "V102UiCheck.java"], "com.mg4.launcher.ui.V102UiCheck")
        print(out)
        self.assertEqual(code, 0, out)
        self.assertIn("TUTTE OK", out)


if __name__ == "__main__":
    unittest.main()
