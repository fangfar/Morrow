"""Package the static website and the app's release configuration."""
import hashlib
import re
import subprocess
import shutil
import sys
import json
import html
from pathlib import Path
from urllib.parse import urlsplit

ROOT = Path(__file__).resolve().parents[1]


def mirror_apk(output, url):
    match = re.fullmatch(r'https://github\.com/fangfar/Morrow/releases/download/(v[0-9.]+)/(Morrow-[0-9.]+\.apk)', url)
    if not match:
        raise ValueError('Unexpected release URL')
    tag, name = match.groups()
    def fetch(address):
        return subprocess.check_output(['curl', '--proto', '=https', '-fsSL', '--retry', '2',
                                        '--max-time', '90', address])
    release = json.loads(fetch('https://api.github.com/repos/fangfar/Morrow/releases/tags/' + tag))
    asset, = [a for a in release['assets'] if a['browser_download_url'] == url]
    data = fetch(url)
    if not data or len(data) != asset['size'] or 'sha256:' + hashlib.sha256(data).hexdigest() != asset['digest']:
        raise ValueError('Release APK integrity check failed')
    path = output / 'downloads' / name
    path.parent.mkdir(exist_ok=True)
    path.write_bytes(data)
    return '/downloads/' + name


if __name__ == '__main__':
    config_bytes = (ROOT / 'remote/config.json').read_bytes()
    config = json.loads(config_bytes)
    output = Path(sys.argv[1]) if len(sys.argv) > 1 else ROOT / 'preview/site'
    (output / 'remote').mkdir(parents=True, exist_ok=True)
    shutil.copytree(ROOT / 'web/assets', output / 'assets', dirs_exist_ok=True)
    shutil.copy2(ROOT / 'app/src/main/assets/licenses/noto-serif-cjk.txt', output / 'assets')
    for name in ('index.html', 'styles.css', 'download.js', 'download-count.js', 'theme.js', 'disclosures.js', 'film.js', 'showcase.js'):
        shutil.copy2(ROOT / 'web' / name, output / name)
    page = (output / 'index.html').read_text(encoding='utf-8')
    # Let the first response paint the themed page without another round trip.
    for tag, name, marker in (
        ('style', 'styles.css', '<link rel="stylesheet" href="styles.css?v=paper-2">'),
        ('script', 'theme.js', '<script src="theme.js?v=paper-2"></script>'),
    ):
        source = (output / name).read_text(encoding='utf-8')
        if page.count(marker) != 1 or f'</{tag}' in source.lower():
            raise ValueError(f'Cannot inline {name}')
        page = page.replace(marker, f'<{tag}>{source}</{tag}>')
    for edition in ('lite',):
        url = config['android'][edition + 'ApkUrl']
        parsed = urlsplit(url)
        if (parsed.scheme != 'https' or parsed.netloc != 'github.com' or parsed.query or parsed.fragment
                or not parsed.path.startswith('/fangfar/Morrow/releases/download/') or not parsed.path.endswith('.apk')):
            raise ValueError(f'Invalid {edition} APK URL')
        old = f'data-download="{edition}" href="https://github.com/fangfar/Morrow/releases/latest"'
        if page.count(old) != 1:
            raise ValueError(f'Missing {edition} download link')
        if '--mirror-apk' in sys.argv[2:]:
            local = mirror_apk(output, url)
            # Only redirect fields that refer to this exact verified asset.
            for key in ('apkUrl', 'liteApkUrl', 'fullApkUrl'):
                if config['android'].get(key) == url:
                    config['android'][key] = 'https://morrow.xvyan.cn' + local
            config_bytes = (json.dumps(config, ensure_ascii=False, indent=2) + '\n').encode('utf-8')
            if len(config_bytes) > 65536:
                raise ValueError('Published configuration exceeds 64 KiB')
            prefix = (output / local.lstrip('/')).read_bytes()[:65536]
            digest = hashlib.sha256(prefix).hexdigest()
            page = page.replace(old, f'data-prefix="{digest}" data-mirror-download download href="{local}"')
            page = page.replace('<a href="https://github.com/fangfar/Morrow/releases/latest">手动下载</a>',
                                f'<a href="{html.escape(url, quote=True)}">GitHub 备用下载</a>')
            page = page.replace('<p class="facts" data-download-count',
                                f'<p class="facts"><a href="{html.escape(url, quote=True)}">GitHub 备用下载</a></p>\n        <p class="facts" data-download-count')
        else:
            page = page.replace(old, f'data-download="{edition}" href="{html.escape(url, quote=True)}"')
    (output / 'index.html').write_text(page, encoding='utf-8')
    (output / 'remote/config.json').write_bytes(config_bytes)
    (output / '.nojekyll').touch()
