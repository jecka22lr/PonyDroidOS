# emoji.py <NotoColorEmoji.ttf> <out.ttf>: messenger-style smileys drawn here, every other Noto (OFL) picture as outlined
# pixel art, on one 34x32 grid. Needs fonttools and pillow.
import io, math, sys
from fontTools.ttLib import TTFont
from PIL import Image, ImageChops, ImageColor, ImageDraw, ImageEnhance, ImageFilter

W, H, S = 34, 32, 8                         # the pixel grid; drawn 8 times larger, stored 2 times larger
INK, RED, TEAR = '#201400', '#e0142c', '#38a8f0'
SKIN = {'': ('#fff99c', '#ffd21c', '#f0a000', '#7a4600'), 'red': ('#ffb088', '#f04820', '#b81c08', '#580800'),
        'blue': ('#e0f8ff', '#70c8f8', '#2888d8', '#083c78'), 'green': ('#ecffa0', '#a0d030', '#5c9810', '#2c4c00'),
        'clown': ('#ffffff', '#f4f4f8', '#b8bcc8', '#404450'), 'devil': ('#ff9ccc', '#d83090', '#981468', '#480030')}

# code point: eyes, mouth, extras
FACES = {
 0x1F600: 'dot open', 0x1F601: 'arc teeth', 0x1F602: 'arc open tears', 0x1F603: 'tall open', 0x1F604: 'arc open',
 0x1F605: 'arc open sweat', 0x1F606: 'squint open', 0x1F607: 'arc smile halo', 0x1F608: 'mad smile horns devil', 0x1F47F: 'mad frown horns devil',
 0x1F609: 'wink smile', 0x1F60A: 'arc smile blush', 0x263A: 'arc smile blush', 0x1F60B: 'arc lick', 0x1F60C: 'shut smile',
 0x1F60D: 'heart open', 0x1F60E: 'shades smile', 0x1F60F: 'side smirk', 0x1F610: 'dot flat', 0x1F611: 'line flat',
 0x1F612: 'side frown', 0x1F613: 'shut frown sweat', 0x1F614: 'shut flat sad', 0x1F615: 'dot slant', 0x1F616: 'squint wave',
 0x1F617: 'dot kiss', 0x1F618: 'wink kiss love', 0x1F619: 'arc kiss', 0x1F61A: 'shut kiss blush', 0x1F61B: 'dot tongue',
 0x1F61C: 'wink tongue', 0x1F61D: 'squint tongue', 0x1F61E: 'shut frown sad', 0x1F61F: 'dot frown sad', 0x1F620: 'mad frown',
 0x1F621: 'mad frown red', 0x1F622: 'dot frown sad tear', 0x1F623: 'squint frown', 0x1F625: 'dot frown sad sweat',
 0x1F626: 'dot gape', 0x1F627: 'dot gape sad', 0x1F628: 'wide gape sad blue', 0x1F629: 'shut gape sad', 0x1F62B: 'squint gape',
 0x1F62C: 'dot teeth', 0x1F62D: 'shut gape stream', 0x1F62E: 'dot o', 0x1F62F: 'dot o up', 0x1F630: 'dot gape sad sweat blue',
 0x1F632: 'wide gape up', 0x1F633: 'wide flat blush', 0x1F634: 'shut o zzz', 0x1F635: 'cross o', 0x1F636: 'dot none',
 0x1F641: 'dot frown', 0x2639: 'dot frown', 0x1F642: 'dot smile', 0x1F643: 'dot smile over', 0x1F644: 'roll flat',
 0x1F913: 'glasses teeth', 0x1F922: 'mad wave green', 0x1F928: 'dot flat brow', 0x1F929: 'star open', 0x1F92A: 'odd tongue',
 0x1F970: 'arc smile blush love', 0x1F972: 'arc smile tear', 0x1F974: 'odd wave', 0x1F975: 'dot tongue sweat red', 0x1F976: 'dot teeth blue',
 0x1F97A: 'big frown sad', 0x1F624: 'mad frown steam', 0x1F62A: 'shut o bubble', 0x1F631: 'wide gape up blue cheeks', 0x1F637: 'shut none mask',
 0x1F910: 'dot zip', 0x1F911: 'cash open', 0x1F912: 'dot slant sad thermo', 0x1F914: 'dot slant brow chin', 0x1F915: 'dot frown bandage',
 0x1F917: 'arc smile blush hug', 0x1F920: 'dot open hat', 0x1F921: 'dot smile clown', 0x1F923: 'squint open tears tilt', 0x1F924: 'shut smile drool',
 0x1F925: 'dot flat nose', 0x1F927: 'squint none tissue', 0x1F92B: 'dot o hush', 0x1F92C: 'mad curse red', 0x1F92D: 'arc none cover',
 0x1F92E: 'squint gape sick', 0x1F92F: 'wide gape burst', 0x1F971: 'shut gape yawn', 0x1F973: 'arc smile party', 0x1F978: 'glasses none tache',
 0x1F9D0: 'dot flat monocle'}


def draw(spec):
    eyes, mouth, *extra = spec.split()
    im = Image.new('RGBA', (W * S, H * S)); d = ImageDraw.Draw(im)
    lit, mid, low, edge = next((SKIN[e] for e in extra if e in SKIN), SKIN[''])
    box = lambda x, y, rx, ry: [(x - rx) * S, (y - ry) * S, (x + rx) * S, (y + ry) * S]
    oval = lambda x, y, rx, ry, c: d.ellipse(box(x, y, rx, ry), fill=c)
    arc = lambda x, y, rx, ry, a, b, w=1.5, c=INK: d.arc(box(x, y, rx, ry), a, b, fill=c, width=int(w * S))
    line = lambda c, w, *p: d.line([(x * S, y * S) for x, y in p], fill=c, width=int(w * S), joint='curve')
    poly = lambda c, *p: d.polygon([(x * S, y * S) for x, y in p], fill=c)
    def heart(x, y, r, c=RED):
        oval(x - r * .5, y - r * .3, r * .58, r * .6, c); oval(x + r * .5, y - r * .3, r * .58, r * .6, c)
        poly(c, (x - r * 1.02, y - r * .05), (x + r * 1.02, y - r * .05), (x, y + r * 1.1))
    def star(x, y, r, c):
        poly(c, *[(x + math.sin(i * math.pi / 5) * r * (1 if i % 2 == 0 else .45), y - math.cos(i * math.pi / 5) * r * (1 if i % 2 == 0 else .45)) for i in range(10)])
    def drop(x, y, r):
        for q, c in ((r + .9, '#0c4c88'), (r, TEAR)): poly(c, (x, y - q * 2), (x - q * .9, y), (x + q * .9, y)); oval(x, y, q, q, c)

    def hand(x, y, rx, ry): oval(x, y, rx + 1, ry + 1, edge); oval(x, y, rx, ry, mid)
    text = lambda x, y, w, c, *lines: [line(c, w, *[(x + a, y + b) for a, b in l]) for l in lines]
    DOLLAR = ([(2, -2), (0, -3), (-2, -2), (-2, 0), (2, 0), (2, 2), (0, 3), (-2, 2)], [(0, -4.4), (0, 4.4)])

    if 'clown' in extra:
        for x in (4.5, 29.5): oval(x, 10, 4.5, 5.5, '#700010'); oval(x, 10, 3.4, 4.4, RED)
    if 'horns' in extra:
        for k in (-1, 1): poly(edge, (17 + k * 13, 0), (17 + k * 12, 10), (17 + k * 4, 5)); poly(low, (17 + k * 11.8, 2), (17 + k * 11, 8), (17 + k * 6, 5))
    oval(17, 17, 14, 14, edge); oval(17, 17, 12.8, 12.8, low)
    a, b = (ImageColor.getrgb(c) for c in (low, mid))
    for i in range(24):                      # the ball, lit from above
        t = i / 23; oval(17, 16.6 - t * 1.6, 12.6 - t * 3.6, 12.4 - t * 4, tuple(int(p + (q - p) * min(1, t * 1.6)) for p, q in zip(a, b)))
    oval(17, 8, 8, 3, lit)
    if 'blush' in extra: oval(8.5, 19, 2.8, 1.8, '#ff8060'); oval(25.5, 19, 2.8, 1.8, '#ff8060')

    y = 14
    for k, x in ((-1, 12), (1, 22)):
        e = eyes if eyes not in ('wink', 'odd') else {'wink': ('dot', 'wink'), 'odd': ('wide', 'dot')}[eyes][k > 0]
        if e == 'dot': oval(x, y, 1.7, 2.7, INK)
        elif e == 'tall': oval(x, y - .5, 1.9, 3.7, INK)
        elif e == 'arc': arc(x, y + 1.5, 3, 3.5, 190, 350, 1.7)
        elif e == 'shut': arc(x, y - 1, 3, 3, 15, 165, 1.6)
        elif e in ('line', 'wink'): line(INK, 1.8, (x - 2.8, y), (x + 2.8, y))
        elif e == 'squint': line(INK, 1.6, (x + k * 2.6, y - 3), (x - k * 2, y), (x + k * 2.6, y + 3))
        elif e == 'cross': line(INK, 1.6, (x - 2.5, y - 2.5), (x + 2.5, y + 2.5)); line(INK, 1.6, (x + 2.5, y - 2.5), (x - 2.5, y + 2.5))
        elif e == 'cash': text(x, y, 1.2, '#086010', *DOLLAR)
        elif e == 'heart': heart(x, y, 4.2)
        elif e == 'star': star(x, y, 5, '#902000'); star(x, y, 3.8, '#ff5020')
        elif e == 'mad': oval(x, y + 1, 1.7, 2.3, INK); line(INK, 1.7, (x + k * 4, y - 4.5), (x - k * 2.5, y - 1.5))
        elif e in ('wide', 'side', 'roll', 'big', 'glasses'):
            r = 4.6 if e == 'glasses' else 3.9
            oval(x, y, r, r, INK); oval(x, y, r - 1.1, r - 1.1, 'white')
            if e == 'big': oval(x, y, 2.9, 2.9, INK); oval(x - 1, y - 1.2, 1.2, 1.2, 'white')
            else: oval(x + (1.5 if e == 'side' else 0), y - (1.8 if e == 'roll' else 0), 1.4, 1.4, INK)
            if e == 'side': poly(mid, (x - 4, y - 4), (x + 4, y - 4), (x + 4, y - 1), (x - 4, y - 1)); line(INK, 1.3, (x - 3.8, y - 1), (x + 3.8, y - 1))
        elif e == 'shades': poly(INK, (x - 5, y - 3), (x + 5, y - 3), (x + 3.5, y + 3.5), (x - 3.5, y + 3.5)); line('#8090b0', 1.2, (x - 3, y - 1), (x - 1, y - 1))
        if 'sad' in extra: line(INK, 1.3, (x - k * 1.5, y - 6), (x + k * 3, y - 4.2))
        if 'up' in extra: arc(x, y - 4, 3, 2.5, 200, 340, 1.3)
        if 'brow' in extra and k > 0: arc(x, y - 4, 3.5, 3, 190, 350, 1.5)
    if eyes in ('shades', 'glasses'): line(INK, 1.4, (4, y - 2), (30, y - 2)) if eyes == 'shades' else line(INK, 1.4, (15.8, y), (18.2, y))

    if mouth == 'smile': arc(17, 17, 7.5, 8, 20, 160, 1.8)
    elif mouth in ('open', 'lick', 'tongue'):
        if mouth == 'open':
            d.pieslice(box(17, 19, 8.2, 9), 0, 180, fill=INK); d.pieslice(box(17, 19.8, 6.8, 7), 0, 180, fill='#a01020')
            d.rectangle([10.6 * S, 20 * S, 23.4 * S, 22 * S], fill='white'); oval(17, 25.8, 3.2, 1.5, '#ff6070')
        else:
            x = 17 if mouth == 'tongue' else 21
            arc(17, 17, 7.5, 6, 10, 170, 1.8); d.rounded_rectangle([(x - 3.6) * S, 21.5 * S, (x + 3.6) * S, 30 * S], 3 * S, fill='#880818')
            d.rounded_rectangle([(x - 2.5) * S, 22.5 * S, (x + 2.5) * S, 29 * S], 2 * S, fill='#ff5068'); line('#c02038', .9, (x, 22.5), (x, 26))
    elif mouth == 'teeth':
        d.rounded_rectangle([9 * S, 19 * S, 25 * S, 26 * S], 3 * S, fill=INK); d.rounded_rectangle([10.2 * S, 20.2 * S, 23.8 * S, 24.8 * S], 2 * S, fill='white')
        line('#889', .8, (10, 22.5), (24, 22.5)); [line('#889', .8, (x, 20), (x, 25)) for x in (13.5, 17, 20.5)]
    elif mouth == 'flat': line(INK, 1.8, (12, 23), (22, 23))
    elif mouth == 'slant': line(INK, 1.8, (12.5, 24), (21.5, 21.5))
    elif mouth == 'smirk': arc(18, 18, 6, 5.5, 10, 120, 1.8)
    elif mouth == 'frown': arc(17, 27, 6, 5.5, 205, 335, 1.8)
    elif mouth == 'wave': line(INK, 1.7, (10, 24), (12.5, 21.5), (15, 24), (17.5, 21.5), (20, 24), (22.5, 21.5), (24, 23.5))
    elif mouth == 'o': oval(17, 23.5, 2.7, 3, INK); oval(17, 24, 1.4, 1.7, '#a01020')
    elif mouth == 'gape': oval(17, 24, 4.6, 4.2, INK); oval(17, 25.2, 3, 2.4, '#a01020')
    elif mouth == 'kiss': arc(16.5, 21, 2.2, 1.9, 250, 90, 1.5); arc(16.5, 24.4, 2.2, 1.9, 270, 110, 1.5)

    elif mouth == 'zip':
        line(INK, 3, (9, 23), (25, 23)); line('#d0d4dc', 1.4, (9.5, 23), (24.5, 23)); [line(INK, .8, (x, 21.5), (x, 24.5)) for x in (12, 15, 18, 21)]; oval(25, 25, 1.9, 2.6, INK); oval(25, 25, .8, 1.4, '#d0d4dc')
    elif mouth == 'curse':
        d.rectangle([5 * S, 19 * S, 29 * S, 27 * S], fill=INK)
        text(9.5, 23, 1, 'white', [(-1, -2.5), (-1, 2.5)], [(1, -2.5), (1, 2.5)], [(-2.2, -1), (2.2, -1)], [(-2.2, 1), (2.2, 1)])
        text(15, 23, .9, 'white', *[[(a * .7, b * .7) for a, b in l] for l in DOLLAR]); text(20, 23, 1.2, 'white', [(0, -2.6), (0, .8)], [(0, 1.8), (0, 2.8)])
        text(25, 23, 1, 'white', [(-1.8, -1.8), (1.8, 1.8)], [(1.8, -1.8), (-1.8, 1.8)], [(0, -2.5), (0, 2.5)])

    if 'mask' in extra:
        line('#607080', 1.2, (4, 17), (10, 20)); line('#607080', 1.2, (30, 17), (24, 20)); d.rounded_rectangle([8 * S, 17.5 * S, 26 * S, 29 * S], 3 * S, fill='#607080')
        d.rounded_rectangle([9.2 * S, 18.7 * S, 24.8 * S, 27.8 * S], 2 * S, fill='white'); [line('#b0c4d4', .9, (11, h), (23, h)) for h in (21.5, 24.5)]
    if 'steam' in extra:
        for x in (6, 28): oval(x, 25, 5, 3.8, '#607080'); oval(x, 25, 4, 2.8, 'white')
    if 'bubble' in extra: oval(23.5, 21.5, 4.6, 4.6, '#0c4c88'); oval(23.5, 21.5, 3.6, 3.6, '#a0dcff'); oval(22.4, 20, 1, 1, 'white')
    if 'cheeks' in extra: hand(6, 23, 3.4, 6); hand(28, 23, 3.4, 6)
    if 'thermo' in extra: line(INK, 3.4, (19, 23), (28, 27)); line('white', 2, (19, 23), (28, 27)); line(RED, 1, (22, 24.3), (28, 27))
    if 'chin' in extra: hand(12, 28, 5, 2.6); hand(9, 24.5, 1.7, 3.2)
    if 'bandage' in extra: line('#807868', 6, (3, 11), (31, 5)); line('white', 4.2, (4, 10.8), (30, 5.2)); line('#c8c0b0', .8, (6, 11), (28, 6.2))
    if 'hug' in extra:
        for k in (-1, 1): hand(17 + k * 11, 26, 3.6, 4); [line(edge, .8, (17 + k * (9.5 + n * 1.7), 23), (17 + k * (9.5 + n * 1.7), 25.5)) for n in (0, 1, 2)]
    if 'hat' in extra: oval(17, 9, 16, 3, '#3c1c04'); poly('#3c1c04', (8, 9), (10, .5), (24, .5), (26, 9)); oval(17, 8.6, 14.8, 1.8, '#a05c20'); poly('#a05c20', (9.6, 7), (11, 1.7), (23, 1.7), (24.4, 7)); line(RED, 1.4, (9.6, 7), (24.4, 7))
    if 'clown' in extra: oval(17, 19, 3.4, 3.2, '#700010'); oval(17, 19, 2.4, 2.2, RED); oval(8.5, 21, 2, 1.6, '#ff9090'); oval(25.5, 21, 2, 1.6, '#ff9090')
    if 'drool' in extra: drop(22.5, 26, 2.2)
    if 'nose' in extra: line(edge, 4.6, (17, 18), (30, 18)); line(mid, 2.6, (17, 18), (29.6, 18))
    if 'tissue' in extra: poly('#607080', (9, 19), (25, 19), (29, 31), (17, 28), (5, 31)); poly('white', (10.4, 20.2), (23.6, 20.2), (26.8, 28.9), (17, 26.6), (7.2, 28.9))
    if 'hush' in extra: d.rounded_rectangle([14.6 * S, 18 * S, 19.4 * S, 30 * S], 2 * S, fill=edge); d.rounded_rectangle([15.8 * S, 19.2 * S, 18.2 * S, 30 * S], 1 * S, fill=lit); hand(17, 29, 5, 2)
    if 'cover' in extra or 'yawn' in extra: hand(17 + 4 * ('yawn' in extra), 25, 6.5, 4); [line(edge, .8, (x + 4 * ('yawn' in extra), 22.5), (x + 4 * ('yawn' in extra), 25)) for x in (14, 17, 20)]
    if 'sick' in extra: poly('#2c4c00', (12.6, 24), (21.4, 24), (23, 32), (11, 32)); poly('#90d020', (13.8, 24), (20.2, 24), (21.6, 31), (12.4, 31))
    if 'burst' in extra:
        for x, h, r in ((9, 6, 5), (17, 4, 5), (25, 6, 5)): oval(x, h, r, r - .6, '#701000')
        for x, h, r in ((9, 6, 3.8), (17, 4, 3.8), (25, 6, 3.8)): oval(x, h, r, r - .6, '#ff7010'); oval(x, h, r * .5, r * .5, '#ffe040')
    if 'party' in extra:
        poly('#401060', (14, 9), (31, 12), (28, -1)); poly('#e040c0', (16, 8.2), (29.4, 10.6), (27, 1.2)); line('#ffe860', 1.3, (20, 6), (28.6, 7.4))
        for x, h, c in ((3, 4, RED), (8, 2, '#20a040'), (2, 27, '#2060e0'), (31, 26, '#20a040'), (31, 18, RED)): d.rectangle([(x - 1) * S, (h - 1) * S, (x + 1) * S, (h + 1) * S], fill=c)
    if 'tache' in extra: oval(17, 19, 2.8, 3.2, edge); oval(17, 18.6, 1.7, 2.2, '#f8b070'); poly('#3c1c04', (17, 21), (26, 24), (24, 27), (17, 24.6), (10, 27), (8, 24))
    if 'monocle' in extra: d.ellipse(box(22, 14, 5, 5), outline='#805000', width=int(1.6 * S)); line('#805000', .9, (26.5, 16), (28, 27)); arc(12, 10, 3.5, 3, 190, 350, 1.5)
    if 'halo' in extra: d.ellipse(box(17, 3.5, 9, 3.3), outline='#805000', width=int(2.6 * S)); d.ellipse(box(17, 3.5, 8.3, 2.7), outline='#ffe860', width=int(1.4 * S))
    if 'tears' in extra: drop(6, 20, 3); drop(28, 20, 3)
    if 'stream' in extra:
        for x in (11, 23): d.rectangle([(x - 2) * S, 16 * S, (x + 2) * S, 28 * S], fill='#0c4c88'); d.rectangle([(x - 1) * S, 16 * S, (x + 1) * S, 28 * S], fill='#80d0ff')
    if 'tear' in extra: drop(9, 22, 2.6)
    if 'sweat' in extra: drop(28, 9, 3)
    if 'love' in extra: heart(27, 24, 6, '#700010'); heart(27, 24, 4.6)
    if 'zzz' in extra:
        for x, y, r in ((22, 9, 2.4), (28, 5, 3)): line('#1840a0', 1.5, (x - r, y - r), (x + r, y - r), (x - r, y + r), (x + r, y + r))
    return im.rotate(180 if 'over' in extra else 25 if 'tilt' in extra else 0)


def phone(arrow):                            # a mobile phone folds
    im = Image.new('RGBA', (W * S, H * S)); d = ImageDraw.Draw(im); x = 13 if arrow else 9
    def plate(a, b, c, e, fill, r=1.5): d.rounded_rectangle([a * S, b * S, c * S, e * S], r * S, fill=fill)
    plate(x, 1, x + 16, 16, '#500818', 2.5); plate(x + 1, 2, x + 15, 15, '#e83858'); plate(x + 2.5, 4, x + 13.5, 13, '#202838', .5); plate(x + 3.5, 5, x + 12.5, 12, '#90e0ff', .3)
    plate(x + 1, 15, x + 15, 18, '#500818', .5); plate(x, 17, x + 16, 31, '#500818', 2.5); plate(x + 1, 18, x + 15, 30, '#e83858'); plate(x + 5.5, 19, x + 10.5, 22.5, '#fff0f0', 1)
    for r in range(2):
        for c in range(3): plate(x + 2.5 + c * 4, 24 + r * 3, x + 5.5 + c * 4, 26 + r * 3, '#fff0f0', .3)
    if arrow: d.polygon([(a * S, b * S) for a, b in ((1, 13), (6, 13), (6, 9), (13, 16), (6, 23), (6, 19), (1, 19))], fill='#083c78'); d.polygon([(a * S, b * S) for a, b in ((2, 14), (7, 14), (7, 11.6), (11.4, 16), (7, 20.4), (7, 18), (2, 18))], fill=TEAR)
    return im


def snap(im):                                # hard edges, as few colours as an old phone picture
    a = im.getchannel('A').point(lambda v: 255 * (v > 110)); rgb = im.convert('RGB').quantize(24, dither=Image.Dither.NONE).convert('RGB')
    rgb.putalpha(a); return rgb


def pixel(im):                               # a Noto picture: smaller, stronger colours, a dark line around it
    im = im.convert('RGBA'); w = Image.new('RGBA', (136, 128)); w.paste(im)
    small = w.resize((W - 2, H - 2), Image.Resampling.BOX); a = small.getchannel('A')
    rgb = ImageEnhance.Color(ImageEnhance.Contrast(small.convert('RGB')).enhance(1.15)).enhance(1.35); rgb.putalpha(a)
    out = Image.new('RGBA', (W, H)); out.paste(snap(rgb), (1, 1)); a = out.getchannel('A')
    ring = ImageChops.subtract(a.filter(ImageFilter.MaxFilter(3)), a); near = out.filter(ImageFilter.MaxFilter(3)).convert('RGB').point(lambda v: v // 4)
    out.paste(near, mask=ring); return out


def png(im):
    b = io.BytesIO(); im = im.resize((W * 2, H * 2), Image.Resampling.NEAREST)
    im.quantize(64, method=Image.Quantize.FASTOCTREE, dither=Image.Dither.NONE).save(b, 'PNG', optimize=True); return b.getvalue()


def main(src, dst):
    f = TTFont(src); glyphs = f['CBDT'].strikeData[0]; cm = f.getBestCmap(); own = {**{cm[c]: draw(s) for c, s in FACES.items()}, cm[0x1F4F1]: phone(False), cm[0x1F4F2]: phone(True)}
    for n, g in glyphs.items():
        m = g.metrics                        # first: reading it loads the old picture
        im = own[n].resize((W, H), Image.Resampling.BOX) if n in own else None
        g.imageData = png(snap(im) if im else pixel(Image.open(io.BytesIO(g.imageData))))
        m.width, m.height, m.BearingX, m.BearingY, m.Advance = W * 2, H * 2, 0, 50, W * 2
    t = f['CBLC'].strikes[0].bitmapSizeTable; t.ppemX = t.ppemY = 54
    for l in (t.hori, t.vert): l.ascender, l.descender, l.widthMax = 50, -14, W * 2
    for r in f['name'].names:
        if r.nameID in (1, 3, 4, 6): r.string = 'PonyEmoji' if r.nameID == 6 else 'Pony Emoji'
    f.save(dst); assert set(TTFont(dst)['CBDT'].strikeData[0]) == set(glyphs)


if __name__ == '__main__': main(*sys.argv[1:3])
