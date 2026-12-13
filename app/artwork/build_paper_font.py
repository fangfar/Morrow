"""Regenerate the offline Paper heading subset. Normal Gradle builds use the committed file."""
from io import BytesIO
from pathlib import Path
import argparse
import xml.etree.ElementTree as ET

from fontTools import subset
from fontTools.ttLib import TTFont


HERE = Path(__file__).resolve().parent
RES = HERE.parent / "src/main/res"
OUTPUT = RES / "font/paper_titles.otf"


def build():
    titles = ET.parse(RES / "values/paper_titles.xml").findall("./string-array[@name='paper_titles']/item")
    if not titles:
        raise ValueError("No fixed headings")
    chars = {ord(c) for title in titles for c in title.text}
    font = TTFont(HERE / "noto_serif_sc.otf", recalcTimestamp=False)
    missing = chars.difference(font.getBestCmap())
    if missing:
        raise ValueError(f"Missing characters in original font: {sorted(missing)}")

    options = subset.Options()
    options.name_IDs = ["*"]
    options.name_languages = ["*"]
    options.notdef_outline = True
    cutter = subset.Subsetter(options=options)
    cutter.populate(unicodes=chars)
    cutter.subset(font)

    # Give the derivative its own name and preserve the original copyright and license.
    family, postscript = "Morrow Paper Titles", "MorrowPaperTitles-Regular"
    names = {1: family, 3: "2.003;" + postscript, 4: family, 6: postscript}
    for record in font["name"].names:
        if record.nameID in names:
            record.string = names[record.nameID].encode(record.getEncoding())
    cff = font["CFF "].cff
    cff.fontNames[0] = postscript
    cff.topDictIndex[0].FamilyName = cff.topDictIndex[0].FullName = family

    data = BytesIO()
    font.save(data)
    data.seek(0)
    result = TTFont(data)
    if set(result.getBestCmap()) != chars or not result["name"].getDebugName(13):
        raise ValueError("Unexpected subset coverage or missing license")
    return data.getvalue()


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--check", action="store_true")
    args = parser.parse_args()
    subset_bytes = build()
    if args.check:
        if OUTPUT.read_bytes() != subset_bytes:
            raise SystemExit("Regenerate paper_titles.otf")
    else:
        OUTPUT.write_bytes(subset_bytes)
    print(f"{OUTPUT.name}: {len(subset_bytes)} bytes")
