"""Check the published feed against the APK and the source release metadata."""
import json
import sys
from pathlib import Path

site = Path(sys.argv[1])
source = json.loads(Path('remote/config.json').read_bytes())
published = json.loads((site / 'remote/config.json').read_bytes())
android = source['android']
origin = android['liteApkUrl']
name = origin.rsplit('/', 1)[1]
assert (site / 'downloads' / name).stat().st_size > 0
page = (site / 'index.html').read_text(encoding='utf-8')
assert f'href="/downloads/{name}"' in page and f'href="{origin}"' in page
for key in ('apkUrl', 'liteApkUrl', 'fullApkUrl'):
    if android.get(key) == origin:
        android[key] = f'https://morrow.xvyan.cn/downloads/{name}'
import hashlib
apk = (site / 'downloads' / name).read_bytes()
android.update(githubApkUrl=origin, apkBytes=len(apk), apkSha256=hashlib.sha256(apk).hexdigest())
assert source == published, 'Only matching APK links may change in the published feed'
