"""Prints every picture of a folder as a small JPEG (base64) between SHOT lines, so it can be read from the job log."""
import base64, io, pathlib, sys
from PIL import Image
for f in sorted(pathlib.Path(sys.argv[1]).glob('*.png')):
    try:
        im = Image.open(f).convert('RGB')
    except Exception as e:
        print('SHOT-FAIL', f.stem, e); continue
    size = im.size
    im.thumbnail((1280, 1280))
    b = io.BytesIO(); im.save(b, 'JPEG', quality=82)
    j = f.with_suffix('.json')
    print('SHOT-BEGIN', f.stem, '%dx%d' % size, j.read_text().strip() if j.exists() else '')
    t = base64.b64encode(b.getvalue()).decode()
    for i in range(0, len(t), 4000): print('SHOT-DATA', t[i:i + 4000])
    print('SHOT-END', f.stem)
