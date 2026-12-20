# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
"""1.0.1: scelta del menu Guida, margini, conto della retromarcia per versione, confronto delle stazioni (senza Android)."""
import unittest

from javarun import run


class V101Test(unittest.TestCase):
    def test_guida_e_margini(self):
        p = "com/mg4/launcher/ui/"
        code, out = run([p + "GuidaChoice.java", p + "MarginRule.java", p + "V101UiCheck.java"], "com.mg4.launcher.ui.V101UiCheck")
        print(out)
        self.assertEqual(code, 0, out)
        self.assertIn("TUTTE OK", out)

    def test_retro_e_stazioni(self):
        p = "com/mg4/launcher/svc/"
        code, out = run([p + "RetroCount.java", p + "StationSame.java", p + "V101SvcCheck.java"], "com.mg4.launcher.svc.V101SvcCheck")
        print(out)
        self.assertEqual(code, 0, out)
        self.assertIn("TUTTE OK", out)


if __name__ == "__main__":
    unittest.main()
