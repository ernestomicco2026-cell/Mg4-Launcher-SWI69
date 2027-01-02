# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
"""1.0.3: levetta (LeverRoute), loghi (parole generiche, «#», logo DAB), MG4 Radio, officina comune e tema, grafico dei
consumi, barra in basso, tocchi vicini nel menu Clima."""
import unittest

from javarun import run


class V103Test(unittest.TestCase):
    def test_regole(self):
        p = "com/mg4/launcher/svc/"
        names = ("LeverRoute", "LogoMatch", "DabLogoRule", "CheckGate", "RadioLinkRule", "OfficinaRule", "TemaRule",
                 "ConsumptionMath", "BarMusicRule", "TouchGuard", "LockedBoot", "CrashSplit", "V103Check")
        code, out = run([p + n + ".java" for n in names], "com.mg4.launcher.svc.V103Check")
        print(out)
        self.assertEqual(code, 0, out)
        self.assertIn("TUTTE OK", out)

    def test_feste_sicure(self):
        """Aggiunta finale, punto 1: raggio 0/negativo/NaN, nessuna zona libera, prova con la vista a misura zero."""
        code, out = run(["com/mg4/launcher/ui/FestiveSafe.java", "com/mg4/launcher/ui/FestiveSafeCheck.java"],
                        "com.mg4.launcher.ui.FestiveSafeCheck")
        print(out)
        self.assertEqual(code, 0, out)
        self.assertIn("TUTTE OK", out)


    def test_v104(self):
        """1.0.4 correttiva: levetta, grafico, titoli turchi, gomme in marcia, fari, copertine USB."""
        code, out = run(["com/mg4/launcher/svc/LeverRoute.java", "com/mg4/launcher/svc/ConsumptionMath.java",
                         "com/mg4/launcher/svc/TitleFix.java", "com/mg4/launcher/svc/TyreTempRule.java",
                         "com/mg4/launcher/svc/UsbArtRule.java", "com/mg4/launcher/ui/FigureRule.java",
                         "com/mg4/launcher/svc/V104Check.java"], "com.mg4.launcher.svc.V104Check")
        print(out)
        self.assertEqual(code, 0, out)
        self.assertIn("TUTTE OK", out)

    def test_v105(self):
        """1.0.5: frecce sulla figura in marcia, riscaldamento nella Guida, tendina, arresti col nome dell'app."""
        code, out = run(["com/mg4/launcher/svc/FigureLeverRule.java", "com/mg4/launcher/svc/CrashSplit.java",
                         "com/mg4/launcher/svc/LeverRoute.java", "com/mg4/launcher/svc/FavCycle.java",
                         "com/mg4/launcher/ui/GuidaChoice.java", "com/mg4/launcher/svc/V105Check.java"],
                        "com.mg4.launcher.svc.V105Check")
        print(out)
        self.assertEqual(code, 0, out)
        self.assertIn("TUTTE OK", out)


if __name__ == "__main__":
    unittest.main()
