"""Run the same business regressions locally and in CI (JDK 17 required)."""
from pathlib import Path
import subprocess
import tempfile
import xml.etree.ElementTree as ET

root = Path(__file__).resolve().parent.parent
manifest = ET.parse(root / "app/src/main/AndroidManifest.xml")
android_name = "{http://schemas.android.com/apk/res/android}name"
assert any(action.get(android_name) == "android.provider.Telephony.SMS_DELIVER" for action in manifest.findall("./queries/intent/action")), "default SMS package visibility missing"
source_root = root / "app/src/main/java"
tests = sorted((root / "tests").glob("*Test.java"))
if not tests:
    raise RuntimeError("No Java business tests found")
with tempfile.TemporaryDirectory() as output:
    # Let javac follow each test's dependencies. The output path includes its actual Java package.
    subprocess.run(
        ["javac", "-encoding", "UTF-8", "-sourcepath", str(source_root), "-d", output, *map(str, tests)],
        cwd=root, check=True,
    )
    for test in tests:
        matches = list(Path(output).rglob(test.stem + ".class"))
        if len(matches) != 1:
            raise RuntimeError(f"Expected one compiled class for {test.name}, found {len(matches)}")
        name = ".".join(matches[0].relative_to(output).with_suffix("").parts)
        subprocess.run(["java", "-ea", "-cp", output, name], cwd=root, check=True)
