"""Check the static site's local resources, links and accessibility basics."""
from html.parser import HTMLParser
from pathlib import Path
from urllib.parse import unquote, urlsplit
import json
import subprocess
import sys
import tempfile

ROOT = Path(__file__).resolve().parents[1] / 'web'


class SiteParser(HTMLParser):
    def __init__(self):
        super().__init__(convert_charrefs=True)
        self.ids = set()
        self.links = []
        self.downloads = {}
        self.heading_count = 0
        self.video_count = 0
        self.disclosures = []

    def handle_starttag(self, tag, attrs):
        attrs = dict(attrs)
        if 'id' in attrs:
            assert attrs['id'] not in self.ids, f"Duplicate id: {attrs['id']}"
            self.ids.add(attrs['id'])
        if 'data-download' in attrs:
            self.downloads[attrs['data-download']] = attrs.get('class', '').split()
        if tag == 'details':
            self.disclosures.append(attrs['id'])
            assert 'open' not in attrs, 'Supplementary information starts collapsed'
        self.heading_count += tag == 'h1'
        if tag == 'img':
            assert 'alt' in attrs, 'Image needs an alt attribute'
            assert int(attrs.get('width', 0)) > 0 and int(attrs.get('height', 0)) > 0, 'Image needs dimensions'
        if attrs.get('id') == 'film':
            assert tag == 'figure', 'Show the film directly on the page'
        if tag == 'video':
            self.video_count += 1
            assert 'src' not in attrs, 'Wait for a play request before assigning the file'
            assert 'controls' in attrs and 'playsinline' in attrs, 'Support inline playback on mobile'
            assert attrs.get('preload') == 'none' and 'autoplay' not in attrs, 'Do not load the film on page entry'
        if tag == 'source' and 'srcset' in attrs:
            self.links.extend(item.strip().split()[0] for item in attrs['srcset'].split(','))
        for key in ('href', 'src', 'data-poster'):
            if key in attrs:
                self.links.append(attrs[key])


html = (ROOT / 'index.html').read_text(encoding='utf-8')
assert html.count('data-download="lite"') == 1 and 'data-download="full"' not in html
assert '下载安卓版' in html
assert 'href="https://github.com/fangfar/Morrow"' in html
page = SiteParser()
page.feed(html)
page.close()
assert page.video_count == 1 and 'film' in page.ids, 'Site needs one inline film'
assert page.heading_count == 1, 'Site needs one primary heading'
assert page.disclosures == ['changelog', 'privacy'], 'Supplementary information belongs at the bottom'
assert html.index('id="download"') < html.index('id="changelog"') < html.index('id="privacy"') < html.index('</main>')
assert 'button' in page.downloads['lite'] and 'secondary' not in page.downloads['lite'], 'Download needs the primary button'
for link in page.links:
    uri = urlsplit(link)
    if uri.scheme or uri.netloc:
        assert uri.scheme == 'https' and uri.hostname and not uri.username and not uri.password, link
    elif uri.path:
        target = (ROOT / unquote(uri.path)).resolve()
        assert target.is_relative_to(ROOT.resolve()) and target.is_file(), f'Missing local resource: {link}'
    elif uri.fragment:
        assert unquote(uri.fragment) in page.ids, f'Missing anchor: {link}'
    else:
        raise AssertionError(f'Empty link: {link}')
print(f'Website checks passed: {len(page.links)} links and resources')

with tempfile.TemporaryDirectory() as directory:
    subprocess.run([sys.executable, str(ROOT / 'build.py'), directory], check=True)
    generated = (Path(directory) / 'index.html').read_text(encoding='utf-8')
    for link in page.links:
        uri = urlsplit(link)
        if not uri.scheme and uri.path:
            assert (Path(directory) / unquote(uri.path)).is_file(), f'Unpackaged resource: {link}'
    assert (Path(directory) / 'assets/noto-serif-cjk.txt').is_file(), 'Bundle the heading font license'
    film_links = [urlsplit(link) for link in page.links if link.startswith('assets/film/')]
    versions = {link.query for link in film_links}
    assert len(versions) == 1 and '' not in versions, 'Use one cache version for the film and its posters'
    for view in ('wide', 'tall'):
        for suffix in ('webp', 'mp4'):
            name = f'assets/film/morrow-{view}.{suffix}'
            assert any(link.path == name for link in film_links) and (Path(directory) / name).is_file(), f'Missing film asset: {name}'
    config_bytes = (Path(directory) / 'remote/config.json').read_bytes()
    assert config_bytes == (ROOT.parent / 'remote/config.json').read_bytes(), 'Preserve the app update feed'
    config = json.loads(config_bytes)
    for edition in ('lite',):
        assert f'data-download="{edition}" href="{config["android"][edition + "ApkUrl"]}"' in generated, f'{edition} must link directly to its APK without JavaScript'
