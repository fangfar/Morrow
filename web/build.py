"""Package the static website and the app's release configuration."""
import shutil
import sys
import json
import html
from pathlib import Path
from urllib.parse import urlsplit

ROOT = Path(__file__).resolve().parents[1]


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
        page = page.replace(old, f'data-download="{edition}" href="{html.escape(url, quote=True)}"')
    (output / 'index.html').write_text(page, encoding='utf-8')
    (output / 'remote/config.json').write_bytes(config_bytes)
    (output / '.nojekyll').touch()
