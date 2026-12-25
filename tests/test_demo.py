"""Run after mvn clean verify with Python 3.9+ and JDK 21."""
import json
import subprocess
import tempfile
import time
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
        jar = ROOT / "target/modelhub.jar"
        args = ["java", "-jar", str(jar), "--server.port=0"]
        if csv is not None:
            (root / "reviews.csv").write_text(csv, encoding="utf-8")
            args.append("--modelhub.reviews=reviews.csv")
        log = root / "startup.log"
        with log.open("wb") as output, subprocess.Popen(
            args, cwd=root, stdout=output, stderr=subprocess.STDOUT
        ) as proc:
            try:
                deadline = time.monotonic() + 45
                while time.monotonic() < deadline:
                    lines = log.read_text(encoding="utf-8", errors="replace").splitlines()
                    if proc.poll() is not None:
                        break
                    for line in lines:
                        if line.startswith("ModelHub http://127.0.0.1:") and line.endswith("/"):
                            yield line.split()[1]
                            return
                    time.sleep(0.1)
                raise RuntimeError("Could not start the demo:\n" + "\n".join(lines[-30:]))
            finally:
                if proc.poll() is None:
                    proc.terminate()
                    try:
                        proc.wait(timeout=10)
                    except subprocess.TimeoutExpired:
                        proc.kill()


def get(url):
    with urlopen(url, timeout=5) as response:
        assert response.headers.get_content_type() == "application/json"
        assert response.headers.get("X-Content-Type-Options") == "nosniff"
        return json.load(response)


class DemoTest(unittest.TestCase):
    def test_report(self):
        with running() as base:
            with urlopen(base, timeout=5) as page:
                self.assertEqual(page.read(), (ROOT / "src/main/resources/static/index.html").read_bytes())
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

    def test_reordered_quoted_rows(self):
        with running('id,text,label\n04,"慢,还没回",neg\n02,"客服说""好""",pos\n') as base:
            rows = get(base + "api/predictions")
            self.assertEqual(rows, [
                {"id": "04", "text": "慢,还没回", "label": "neg", "d": "neg", "q": "neu"},
                {"id": "02", "text": '客服说"好"', "label": "pos", "d": "neu", "q": "pos"},
            ])

    def test_no_pairs(self):
        with running('id,text,label\n06,蓝色的外包装。,neu\n') as base:
            report = get(base + "api/report")
            self.assertEqual(report["valid"]["d"]["total"], 1)
            self.assertEqual(report["valid"]["q"]["total"], 0)
            for stats in report["paired"].values():
                self.assertEqual(stats, {"correct": 0, "total": 0})


if __name__ == "__main__":
    unittest.main()
