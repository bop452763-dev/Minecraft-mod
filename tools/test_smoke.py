"""Executable shared-envelope and generated-sprite regressions, without starting Minecraft."""
from pathlib import Path
import shutil
import subprocess
import tempfile
import unittest
import numpy as np
from PIL import Image
import gen_smoke

ROOT = Path(__file__).resolve().parents[1]


class SmokeTest(unittest.TestCase):
    def test_shared_envelope_and_sight_geometry(self):
        javac = shutil.which("javac")
        java = shutil.which("java")
        self.assertTrue(javac and java, "Java 25 required: set JAVA_HOME and add its bin to PATH")
        source = """
import dev.warfare.combat.SmokeProfile;
public class SmokeContract {
  static void check(boolean b) { if (!b) throw new AssertionError(); }
  public static void main(String[] args) {
    check(SmokeProfile.SCREEN_TICKS == 3 * 400);
    check(SmokeProfile.SCREEN_RADIUS > 4.5);
    int n = SmokeProfile.SCREEN_TICKS;
    check(SmokeProfile.envelope(-1,n) == 0);
    check(SmokeProfile.envelope(0,n) == 0);
    check(SmokeProfile.envelope(n,n) == 0);
    check(SmokeProfile.envelope(n+1,n) == 0);
    check(SmokeProfile.envelope(1,0) == 0);
    double last = 0;
    for (int t=0;t<=60;t++) {
      double now = SmokeProfile.envelope(t,n);
      check(now>=last && now-last<0.026); last=now;
    }
    check(last==1);
    for (int t=60;t<=780;t++) check(SmokeProfile.envelope(t,n)==1);
    for (int t=780;t<=n;t++) {
      double now=SmokeProfile.envelope(t,n);
      check(now<=last && last-now<0.004); last=now;
    }
    double r=SmokeProfile.radius(200,n,7.5);
    check(r==7.5);
    check(SmokeProfile.intersects(-10,0,0,10,0,0,0,0,0,r));
    check(SmokeProfile.intersects(0,0,0,0,0,0,0,0,0,r));
    check(!SmokeProfile.intersects(9,0,0,10,0,0,0,0,0,r));
    check(!SmokeProfile.intersects(-10,5,0,10,5,0,0,0,0,r));
    check(!SmokeProfile.intersects(-10,0,0,10,0,0,0,0,0,0));
    check(SmokeProfile.intersects(-10,0,6,10,0,6,0,0,0,r));
    check(!SmokeProfile.intersects(-10,0,6,10,0,6,0,0,0,
      SmokeProfile.radius(1100,n,7.5)));
    check(!SmokeProfile.intersects(-10,0,6,10,0,6,0,0,0,
      SmokeProfile.radius(10,n,7.5)));
    check(SmokeProfile.PUFFS_PER_EMISSION*SmokeProfile.PUFF_TICKS
      / SmokeProfile.EMIT_INTERVAL <= 48);
    check(SmokeProfile.CLIENT_PARTICLE_BUDGET <= 768);
    check(SmokeProfile.CLIENT_TRAIL_BUDGET <= 256);
    check(SmokeProfile.VIEW_DISTANCE == 64);
  }
}
"""
        with tempfile.TemporaryDirectory() as directory:
            contract = Path(directory) / "SmokeContract.java"
            contract.write_text(source)
            subprocess.run([javac, "-d", directory,
                            str(ROOT / "src/main/java/dev/warfare/combat/SmokeProfile.java"),
                            str(contract)], check=True, capture_output=True, text=True)
            subprocess.run([java, "-cp", directory, "SmokeContract"],
                           check=True, capture_output=True, text=True)

    def test_soft_sprites_match_generator(self):
        for variant, expected in enumerate(gen_smoke.sprites()):
            actual = np.array(Image.open(gen_smoke.TEXTURES / f"smoke_{variant}.png"))
            self.assertTrue(np.array_equal(actual, np.array(expected)), variant)
            self.assertEqual(actual.shape, (64, 64, 4))
            alpha = actual[:, :, 3]
            self.assertEqual(int(alpha[0].max()), 0)
            self.assertEqual(int(alpha[-1].max()), 0)
            self.assertEqual(int(alpha[:, 0].max()), 0)
            self.assertEqual(int(alpha[:, -1].max()), 0)
            self.assertGreater(len(np.unique(alpha)), 100)
            self.assertGreater(int(alpha[32, 32]), 240)


if __name__ == "__main__":
    unittest.main()
