# Headline font for Korean

`headline-ko.woff2` is Pretendard ExtraBold 1.3.9 with only the letters of the Korean headings. A letter that is not in the file appears in the font of the reader's device.

Make the file again after you add or change a Korean heading.

1. Download the font from the [Pretendard repository](https://github.com/orioncactus/pretendard/blob/v1.3.9/packages/pretendard/dist/web/static/woff2/Pretendard-ExtraBold.woff2).
2. Install the tools: `pip install fonttools brotli`
3. Run `python3 app/fonts/subset.py <path to the downloaded font>` in `documentation`.

The license is the [SIL Open Font License 1.1](headline-ko.LICENSE.txt). The license reserves the name Pretendard, so the changed font has a different name.
