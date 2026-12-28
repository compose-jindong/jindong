# Logo

`generate.py` draws every logo file in this repository. Do not edit the output by hand.

The wave between the two grounds is a vibration that fades out. The two grounds are Android and iOS, and they meet where the wave ends.

## Requirements

- Python 3 with NumPy and Pillow
- `rsvg-convert` (librsvg)
- The fonts Bricolage Grotesque and Pretendard, for the text on the banner and the social preview

## Draw the files

```sh
python3 design/logo/generate.py                        # README and documentation
python3 design/logo/generate.py --sample sample        # sample app icons and launch screens
python3 design/logo/generate.py --banner none out.jpg  # banner without a tagline
```

The second command draws only the images. The sample app on the `2.x` branch has the setup that uses them.

The tagline comes from `documentation/lib/tagline.json`. The home page of the documentation reads the same file. After you change the tagline, run the first command again.

## Which file to use

| Size | File |
|---|---|
| 64 px and larger | Sand texture: `public/jindong.png` |
| 33 to 63 px | Flat: `public/jindong-logo.svg` |
| 32 px and smaller | Flat with one crest: `documentation/app/assets/icon.svg` |
| One color | `public/jindong-mark.svg` |

Upload `documentation/app/assets/social-en.jpg` as the social preview in the repository settings.
