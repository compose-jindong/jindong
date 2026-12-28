# README picture

`generate.py` draws the moving picture at the top of the README. Do not edit the output by hand.

The wave is not an illustration. `pattern.mjs` compiles the code in the picture with the pattern classes of `jindong-core`, and the picture shows the result. Height is strength and width is time.

## Requirements

- Python 3 with NumPy and Pillow
- Node.js 22.18 or later
- The pattern engine. Build it with `documentation/engine/README.md`.

## Draw the files

```sh
python3 design/readme/generate.py
```

The command writes four files: `public/readme-{wide,narrow}-{light,dark}.svg`. After you change the code in `pattern.mjs`, change the same code in both README files.

The picture plays three times and then rests. For readers who turn motion off, the README asks for `#still`, which shows the last frame.

## Font

`code.woff2` is JetBrains Mono 2.304 SemiBold with only the letters of the code. Its license is the [SIL Open Font License 1.1](https://github.com/JetBrains/JetBrainsMono/blob/master/OFL.txt).
