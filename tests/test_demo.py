"""End-to-end tests. Run from the repository root with Python 3.9+ and JDK 21."""
import json
import shutil
import subprocess
import tempfile
import unittest
from contextlib import contextmanager
from pathlib import Path
from urllib.error import HTTPError
from urllib.request import Request, urlopen

ROOT = Path(__file__).resolve().parents[1]


@contextmanager
def running(csv=None):
    with tempfile.TemporaryDirectory() as tmp:
        root = Path(tmp)
        for name in ("ModelHub.java", "index.html"):
            shutil.copy(ROOT / name, root)
        shutil.copytree(ROOT / "examples", root / "examples")
        if csv is not None:
            (root / "examples/reviews.csv").write_text(csv, encoding="utf-8")
        with subprocess.Popen(
            ["java", "ModelHub.java", "0"], cwd=root, stdout=subprocess.PIPE,
            encoding="utf-8"
        ) as proc:
            try:
                start = proc.stdout.readline().strip()
                if not start.startswith("ModelHub http://127.0.0.1:"):
                    raise RuntimeError("Could not start the demo: " + start)
                yield start.split()[1]
            finally:
                proc.terminate()


def get(url):
    with urlopen(url, timeout=5) as response:
        return json.load(response)


class DemoTest(unittest.TestCase):
    def test_report(self):
        with running() as base:
            with urlopen(base, timeout=5) as page:
                self.assertEqual(page.read(), (ROOT / "index.html").read_bytes())
            rows = get(base + "api/predictions")
            report = get(base + "api/report")
            self.assertEqual(rows, report["rows"])
            self.assertEqual(len(rows), 6)
            self.assertEqual(rows[-1]["q"], "timeout")
            paired = {"correct": 4, "total": 5}
            self.assertEqual(report["paired"], {"d": paired, "q": paired})
            self.assertEqual(report["valid"], {"d": {"correct": 4, "total": 6}, "q": paired})
            errors = [r["id"] for r in rows if r["d"] != r["label"] or r["q"] != r["label"]]
            self.assertEqual(errors, ["02", "04", "06"])
            for route, method, code in [("ModelHub.java", "GET", 404), ("api/report", "POST", 405)]:
                with self.assertRaises(HTTPError) as err:
                    urlopen(Request(base + route, method=method), timeout=5)
                self.assertEqual(err.exception.code, code)
                err.exception.close()

    def test_no_pairs(self):
        with running('id,text,label\n06,蓝色的外包装。,neu\n') as base:
            report = get(base + "api/report")
            self.assertEqual(report["valid"]["d"]["total"], 1)
            self.assertEqual(report["valid"]["q"]["total"], 0)
            for stats in report["paired"].values():
                self.assertEqual(stats, {"correct": 0, "total": 0})


if __name__ == "__main__":
    unittest.main()
