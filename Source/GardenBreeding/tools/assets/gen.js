// AK Garden Breeding: makes the textures, block models, blockstates and item models (design 5.4).
//   node tools/assets/gen.js
// Petals are drawn in gray and coloured by the tint (tintindex 0); stems and leaves are not tinted.
// The files go to src/main/resources/assets/ak_garden/. Run again after changing the pictures below.
'use strict';
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const ROOT = path.resolve(__dirname, '..', '..');
const ASSETS = path.join(ROOT, 'src', 'main', 'resources', 'assets', 'ak_garden');
const NS = 'ak_garden';

// ---- PNG

const CRC_TABLE = (() => {
	const t = new Uint32Array(256);
	for (let n = 0; n < 256; n++) {
		let c = n;
		for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1;
		t[n] = c >>> 0;
	}
	return t;
})();

function crc32(buf) {
	let c = 0xffffffff;
	for (const b of buf) c = CRC_TABLE[(c ^ b) & 0xff] ^ (c >>> 8);
	return (c ^ 0xffffffff) >>> 0;
}

function chunk(type, data) {
	const len = Buffer.alloc(4);
	len.writeUInt32BE(data.length);
	const td = Buffer.concat([Buffer.from(type, 'ascii'), data]);
	const crc = Buffer.alloc(4);
	crc.writeUInt32BE(crc32(td));
	return Buffer.concat([len, td, crc]);
}

/** pixels: array of rows, each an array of [r,g,b,a]. */
function png(pixels) {
	const h = pixels.length;
	const w = pixels[0].length;
	const ihdr = Buffer.alloc(13);
	ihdr.writeUInt32BE(w, 0);
	ihdr.writeUInt32BE(h, 4);
	ihdr[8] = 8; // bit depth
	ihdr[9] = 6; // RGBA
	const raw = Buffer.alloc(h * (1 + w * 4));
	let o = 0;
	for (const row of pixels) {
		raw[o++] = 0;
		for (const [r, g, b, a] of row) {
			raw[o++] = r;
			raw[o++] = g;
			raw[o++] = b;
			raw[o++] = a;
		}
	}
	return Buffer.concat([
		Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]),
		chunk('IHDR', ihdr),
		chunk('IDAT', zlib.deflateSync(raw)),
		chunk('IEND', Buffer.alloc(0)),
	]);
}

function hex(c) {
	return [parseInt(c.slice(0, 2), 16), parseInt(c.slice(2, 4), 16), parseInt(c.slice(4, 6), 16), 255];
}

const CLEAR = [0, 0, 0, 0];

/** rows: {lineNumber: '16 chars'}; palette: {char: 'rrggbb'}; '.' is transparent. */
function art(name, rows, palette) {
	const pixels = [];
	for (let y = 0; y < 16; y++) {
		const line = rows[y] || '................';
		if (line.length !== 16) throw new Error(`${name} row ${y} has ${line.length} pixels: "${line}"`);
		pixels.push([...line].map((ch) => {
			if (ch === '.') return CLEAR;
			if (!palette[ch]) throw new Error(`${name} row ${y}: no colour for '${ch}'`);
			return hex(palette[ch]);
		}));
	}
	return pixels;
}

/**
 * White edge (覆輪) of a picture's petals, drawn untinted over the tinted petals. Only the outer rim gets it:
 * "top" the upper edge and the upper sides (cups), "bottom" the lower edge (hanging bells), "tips" the ends of thin rays (daisies).
 */
function picotee(pixels, side) {
	const opaque = (x, y) => y >= 0 && y < 16 && x >= 0 && x < 16 && pixels[y][x][3] > 0;
	let top = 16, bottom = -1;
	pixels.forEach((row, y) => row.forEach((p, x) => {
		if (opaque(x, y)) { top = Math.min(top, y); bottom = Math.max(bottom, y); }
	}));
	const upper = top + (bottom - top) * 0.55;
	const white = [0xfb, 0xf8, 0xff, 235];
	return pixels.map((row, y) => row.map((p, x) => {
		if (!opaque(x, y)) return CLEAR;
		const up = !opaque(x, y - 1), down = !opaque(x, y + 1), sides = !opaque(x - 1, y) || !opaque(x + 1, y);
		const neighbours = [opaque(x, y - 1), opaque(x, y + 1), opaque(x - 1, y), opaque(x + 1, y)].filter(Boolean).length;
		let edge;
		if (side === 'bottom') edge = down;
		else if (side === 'tips') edge = neighbours <= 1 || (up && y < upper) || (sides && Math.abs(x - 7.5) >= 5);
		else edge = up || (sides && y <= upper);
		return edge ? white : CLEAR;
	}));
}

/** Deterministic noise texture (soil). */
function noise(name, seed, pick) {
	let s = seed >>> 0;
	const rand = () => {
		s = (s * 1664525 + 1013904223) >>> 0;
		return s / 4294967296;
	};
	const pixels = [];
	for (let y = 0; y < 16; y++) {
		const row = [];
		for (let x = 0; x < 16; x++) row.push(hex(pick(x, y, rand())));
		pixels.push(row);
	}
	return pixels;
}

function writeTexture(kind, name, pixels) {
	const file = path.join(ASSETS, 'textures', kind, name + '.png');
	fs.mkdirSync(path.dirname(file), {recursive: true});
	fs.writeFileSync(file, png(pixels));
}

function writeJson(rel, data) {
	const file = path.join(ASSETS, rel);
	fs.mkdirSync(path.dirname(file), {recursive: true});
	fs.writeFileSync(file, JSON.stringify(data, null, 2) + '\n');
}

// ---- pictures

// Stems and leaves: a thin 1-pixel stem in a fresh green, with slender leaves (not tinted).
const GREEN = {h: '8fd468', l: '6dbb4c', L: '58a33c', g: '4a9134', d: '3a7a2a', k: '2e6322'};
// Petals in seven grays (multiplied by the tint): W the lit tips, E the deepest shade.
const GRAY = {W: 'ffffff', V: 'f5f5f5', L: 'e8e8e8', M: 'd6d6d6', N: 'c2c2c2', D: 'a9a9a9', E: '8e8e8e'};
const SEED = {b: '8a6a3a', B: 'b08a50'};

const tulipStem = art('tulip_stem', {
	9: '.......g........',
	10: '.......g........',
	11: '...l...g...hl...',
	12: '...hL..g..hLd...',
	13: '....hL.g.hLd....',
	14: '.....hLgLLd.....',
	15: '......Lgd.......',
}, GREEN);

const tulipSprout = art('tulip_sprout', {
	11: '......h...h.....',
	12: '......lL.lL.....',
	13: '.......lLL......',
	14: '.......gd.......',
	15: '.......g........',
}, GREEN);

const tulipBud = art('tulip_bud', {
	5: '.......V........',
	6: '......VLM.......',
	7: '......LMN.......',
	8: '......MND.......',
	9: '.......D........',
}, GRAY);

// A slim cup with three pointed petal tips.
const tulipSingle = art('tulip_petals_single', {
	2: '......W..V......',
	3: '.....WV.VLM.....',
	4: '.....VLVLMN.....',
	5: '.....VLMLMN.....',
	6: '.....LMLMND.....',
	7: '.....MNMNDE.....',
	8: '......NDDE......',
	9: '.......DE.......',
}, GRAY);

// A peony-flowered tulip: rounded, with layered petals.
const tulipDouble = art('tulip_petals_double', {
	1: '.....W.WV.V.....',
	2: '....WVWVLMLM....',
	3: '....VLVLMLMN....',
	4: '...WVLMVLMNMN...',
	5: '...VLMLMLMNMD...',
	6: '...LMNMLMNMND...',
	7: '....MNDMNDNE....',
	8: '.....NDDDDE.....',
	9: '.......DE.......',
}, GRAY);

const tulipSeedPod = art('tulip_seed_pod', {
	4: '.......bB.......',
	5: '......bBBb......',
	6: '......BbbB......',
	7: '......bBBb......',
	8: '.......bb.......',
}, SEED);

const tulipWithered = art('tulip_withered', {
	6: '.........bb.....',
	7: '........bBBb....',
	8: '.......d.bb.....',
	9: '.......d........',
	10: '..w....d........',
	11: '...ww..d...wd...',
	12: '....wWwd..wW....',
	13: '.....wWdwwW.....',
	14: '......wdWw......',
	15: '......wddd......',
}, {d: '6b5a2e', w: '7d6a3a', W: '5e4e28', b: '6e4a2c', B: '54371f'});

writeTexture('block', 'tulip_stem', tulipStem);
writeTexture('block', 'tulip_withered', tulipWithered);
writeTexture('block', 'tulip_sprout', tulipSprout);
writeTexture('block', 'tulip_bud', tulipBud);
writeTexture('block', 'tulip_petals_single', tulipSingle);
writeTexture('block', 'tulip_petals_double', tulipDouble);
writeTexture('block', 'tulip_picotee_single', picotee(tulipSingle, 'top'));
writeTexture('block', 'tulip_picotee_double', picotee(tulipDouble, 'top'));
writeTexture('block', 'tulip_seed_pod', tulipSeedPod);

// ---- daisy, bellflower, rose (design 4.2.3, stage 7). Sprout, seed pod and withered pictures are shared with the tulip.

const CENTER = {y: 'ffe36a', Y: 'f2c230', o: 'd49a22', b: 'a8701a'};

const daisyStem = art('daisy_stem', {
	10: '.......g........',
	11: '.......g..hl....',
	12: '..hl...g.hL.....',
	13: '...lL..gLd......',
	14: '....Ld.g........',
	15: '.......g........',
}, GREEN);
const daisyBud = art('daisy_bud', {
	6: '.......VL.......',
	7: '......VLMN......',
	8: '.......ND.......',
}, GRAY);
// Thin rays around the eye (the eye is the untinted "daisy_center" layer on top).
const daisySingle = art('daisy_petals_single', {
	0: '.......WV.......',
	1: '...VW..VL..WV...',
	2: '...WLL.LM.LMN...',
	3: '....LLMMMMMN....',
	4: '.VWLLMMMMMMMNND.',
	5: '.VLLMMMMMMMMNDD.',
	6: '....MMMMMMMN....',
	7: '...MND.MN.NDD...',
	8: '...NN..ND..DD...',
	9: '.......DE.......',
}, GRAY);
const daisyDouble = art('daisy_petals_double', {
	0: '......VWWV......',
	1: '..VW.VLWVLM.WV..',
	2: '..WLLVLLMMMLMN..',
	3: '...LLLMMMMMMN...',
	4: 'VWLLMMMMMMMMMNND',
	5: 'VLLMMMMMMMMMMNDD',
	6: '...MMMMMMMMMNN..',
	7: '..MNNMMNNMMNDD..',
	8: '..NN.NDNDDN.DD..',
	9: '......DDEE......',
}, GRAY);
const daisyCenter = art('daisy_center', {
	3: '.......yy.......',
	4: '......yYYo......',
	5: '......YYob......',
	6: '.......bb.......',
}, CENTER);

// An arching stem with three hanging bells.
const bellStem = art('bell_stem', {
	1: '......gggggg....',
	2: '.....g.g....g...',
	3: '.....g......g...',
	4: '..gg.g..........',
	5: '..g..g..........',
	6: '.....g..........',
	7: '.....g..........',
	8: '.....g..........',
	9: '.....g..........',
	10: '..h..g...hl.....',
	11: '..lL.g..hLd.....',
	12: '...lLg.hLd......',
	13: '....lgLLd.......',
	14: '.....gd.........',
	15: '.....g..........',
}, GREEN);
const bellBud = art('bell_bud', {
	3: '.......VL.......',
	4: '.......MN...VL..',
	5: '............MN..',
	6: '..VL............',
	7: '..MN............',
}, GRAY);
const bellSingle = art('bell_petals_single', {
	3: '.......VL.......',
	4: '......VLMN..VL..',
	5: '......LMMD.VLMN.',
	6: '..VL..MNDE.LMMD.',
	7: '.VLMN.L..D.MNDE.',
	8: '.LMMD......L..D.',
	9: '.MNDE...........',
	10: '.L..D...........',
}, GRAY);
const bellDouble = art('bell_petals_double', {
	3: '.......VL.......',
	4: '......VLMN..VL..',
	5: '......LMMD.VLMN.',
	6: '..VL..VLMN.LMMD.',
	7: '.VLMN.MNDE.VLMN.',
	8: '.LMMD.L..D.MNDE.',
	9: '.VLMN......L..D.',
	10: '.MNDE...........',
	11: '.L..D...........',
}, GRAY);

// The rose stem has thorns and a green calyx under the flower.
const roseStem = art('rose_stem', {
	8: '......kgk.......',
	9: '.......g........',
	10: '.......gk.......',
	11: '..hl..kg...hl...',
	12: '...lL..g..hLd...',
	13: '....lLdg.hLd....',
	14: '......Lgkd......',
	15: '.......g........',
}, GREEN);
const roseBud = art('rose_bud', {
	4: '.......V........',
	5: '......VLM.......',
	6: '......LMN.......',
	7: '.......D........',
}, GRAY);
// Single: five open petals around a darker heart (like a wild rose or a poppy).
const roseSingle = art('rose_petals_single', {
	2: '.....VW..WV.....',
	3: '....VLLVVLLM....',
	4: '...VLMLLLLMMN...',
	5: '...LMNMEEMNMN...',
	6: '...MNMEDDENMD...',
	7: '....NDNMMNDD....',
	8: '......DDDE......',
}, GRAY);
// Double: a full rose with petals wound around the middle.
const roseDouble = art('rose_petals_double', {
	1: '......VWWV......',
	2: '....VLWVVLLM....',
	3: '...VLMLLMMLMN...',
	4: '..VLMNMLLNMLMN..',
	5: '..LMLNMDDNLMNM..',
	6: '..MLMNDMMDNMND..',
	7: '...NMNMLLMNND...',
	8: '....DNMMMMND....',
	9: '......DDDE......',
}, GRAY);

for (const [name, pic] of Object.entries({
	daisy_stem: daisyStem, daisy_bud: daisyBud, daisy_petals_single: daisySingle, daisy_petals_double: daisyDouble, daisy_center: daisyCenter,
	bell_stem: bellStem, bell_bud: bellBud, bell_petals_single: bellSingle, bell_petals_double: bellDouble,
	rose_stem: roseStem, rose_bud: roseBud, rose_petals_single: roseSingle, rose_petals_double: roseDouble,
})) writeTexture('block', name, pic);
// The white edge (picotee) sits on the petal tips; bells hang down, so theirs is on the rim of the mouth.
for (const [strain, single, dbl, side] of [['daisy', daisySingle, daisyDouble, 'tips'], ['bell', bellSingle, bellDouble, 'bottom'],
	['rose', roseSingle, roseDouble, 'top']]) {
	writeTexture('block', `${strain}_picotee_single`, picotee(single, side));
	writeTexture('block', `${strain}_picotee_double`, picotee(dbl, side));
}

// Item pictures are separate files on the item atlas: an item model may not mix the block and item atlases (26.x).
const ITEM_PETALS = {tulip: tulipSingle, daisy: daisySingle, bell: bellSingle, rose: roseSingle};
for (const [strain, pic] of Object.entries(ITEM_PETALS)) writeTexture('item', `${strain}_plant_petals`, pic);
writeTexture('item', 'daisy_plant_center', daisyCenter);
// Cut flowers: each strain's single bloom on its own stem (the item model picks it by the strain of ak_garden:variety).
const CUT = {tulip: [tulipSingle, tulipStem], daisy: [daisySingle, daisyStem], bell: [bellSingle, bellStem], rose: [roseSingle, roseStem]};
for (const [strain, [petals, stem]] of Object.entries(CUT)) {
	writeTexture('item', `cut_${strain}_petals`, petals);
	writeTexture('item', `cut_${strain}_stem`, stem);
}

writeTexture('block', 'flowerbed_soil_top', noise('flowerbed_soil_top', 7, (x, y, r) => {
	if (y % 4 === 3) return r < 0.5 ? '3b2716' : '442d1a';
	return r < 0.2 ? '6e4a2c' : r < 0.6 ? '5b3d24' : r < 0.9 ? '52371f' : '7a5a34';
}));
writeTexture('block', 'flowerbed_soil_side', noise('flowerbed_soil_side', 11, (x, y, r) => {
	if (y < 3) return r < 0.5 ? '5b3d24' : '52371f';
	if (y === 3) return r < 0.5 ? '442d1a' : '5b3d24';
	return r < 0.25 ? '8a6242' : r < 0.6 ? '79553a' : r < 0.9 ? '6b4a31' : '96714f';
}));
// Moist soil: darker, with a few wet glints. Sandy soil: lighter, with sand grains.
writeTexture('block', 'moist_flowerbed_soil_top', noise('moist_flowerbed_soil_top', 13, (x, y, r) => {
	if (y % 4 === 3) return r < 0.5 ? '25170c' : '2d1d10';
	return r < 0.05 ? '6a6f78' : r < 0.3 ? '4a3019' : r < 0.7 ? '3d2714' : r < 0.95 ? '352211' : '57391f';
}));
writeTexture('block', 'moist_flowerbed_soil_side', noise('moist_flowerbed_soil_side', 17, (x, y, r) => {
	if (y < 3) return r < 0.5 ? '3d2714' : '352211';
	if (y === 3) return r < 0.5 ? '2d1d10' : '3d2714';
	return r < 0.25 ? '6b4a31' : r < 0.6 ? '5e4029' : r < 0.9 ? '523823' : '7a573a';
}));
writeTexture('block', 'sandy_flowerbed_soil_top', noise('sandy_flowerbed_soil_top', 19, (x, y, r) => {
	if (y % 4 === 3) return r < 0.5 ? '5b4127' : '6a4d2f';
	return r < 0.35 ? 'd8c48e' : r < 0.5 ? 'c9b27a' : r < 0.8 ? '7a5a34' : '6e4a2c';
}));
writeTexture('block', 'sandy_flowerbed_soil_side', noise('sandy_flowerbed_soil_side', 23, (x, y, r) => {
	if (y < 3) return r < 0.4 ? 'd8c48e' : r < 0.7 ? '7a5a34' : '6e4a2c';
	if (y === 3) return r < 0.5 ? '5b4127' : '7a5a34';
	return r < 0.25 ? 'b89a6a' : r < 0.6 ? '8a6242' : r < 0.9 ? '79553a' : 'c9b27a';
}));
// Mulch spread on top: leafy flakes over the soil (drawn as an overlay layer above the top face).
writeTexture('block', 'flowerbed_mulch', noise('flowerbed_mulch', 29, (x, y, r) => {
	if (r < 0.18) return '6b8a3a';
	if (r < 0.4) return '7a5230';
	if (r < 0.55) return '4a3020';
	return CLEAR;
}));

writeTexture('item', 'tulip_plant_base', art('tulip_plant_base', {
	9: '.......gd.......',
	10: '..l....gd....l..',
	11: '...ll..gd..ll...',
	12: '....lLdgdlLd....',
	13: '.....rRRRRr.....',
	14: '....rRrRRrRr....',
	15: '.....rrRRrr.....',
}, {...GREEN, r: '6b4a2b', R: '8a6239'}));

writeTexture('item', 'tulip_seeds', art('tulip_seeds', {
	6: '.....bB....bB...',
	7: '.....Bb....Bb...',
	8: '........bB......',
	9: '........Bb......',
	10: '...bB.......bB..',
	11: '...Bb.......Bb..',
	12: '.......bB.......',
	13: '.......Bb.......',
}, SEED));

const SEED_ROWS = {
	6: '.....bB....bB...',
	7: '.....Bb....Bb...',
	8: '........bB......',
	9: '........Bb......',
	10: '...bB.......bB..',
	11: '...Bb.......Bb..',
	12: '.......bB.......',
	13: '.......Bb.......',
};
writeTexture('item', 'daisy_seeds', art('daisy_seeds', SEED_ROWS, {b: 'b8a878', B: 'd8c898'}));
writeTexture('item', 'bell_seeds', art('bell_seeds', SEED_ROWS, {b: '4a3a2a', B: '6b5a44'}));
writeTexture('item', 'rose_seeds', art('rose_seeds', SEED_ROWS, {b: '8a3020', B: 'b04a30'}));

// Sport fertilizer (design 4.4.2): a small sack with purple sparkles.
writeTexture('item', 'sport_fertilizer', art('sport_fertilizer', {
	1: '..........p.....',
	2: '.....s...pPp....',
	3: '....sSs...p..p..',
	4: '.....s......pPp.',
	5: '......gGg....p..',
	6: '.......g........',
	7: '......lLl.......',
	8: '.....lLLLl......',
	9: '....lLLpLLl.....',
	10: '...lLLpPpLLl....',
	11: '...lLLLpLLLl....',
	12: '...llLLLLLll....',
	13: '....lllllll.....',
}, {l: 'b8a07a', L: 'd8c49a', g: '6b4a2b', G: '8a6239', p: 'b070e0', P: 'e0b0ff', s: 'f0d8ff', S: 'ffffff'}));

writeTexture('item', 'trowel', art('trowel', {
	1: '...........ss...',
	2: '..........sSSs..',
	3: '.........sSSSSs.',
	4: '........sSSSSs..',
	5: '.......sSSSSs...',
	6: '......kSSSSs....',
	7: '.....hksSss.....',
	8: '....hhk.........',
	9: '...hhh..........',
	10: '..hhh...........',
	11: '.Hhh............',
	12: '.HH.............',
}, {s: '8f8f8f', S: 'c8c8c8', k: '4a4a4a', h: '8a5a2b', H: '6b4220'}));

const BRUSH = {h: '8a5a2b', H: '6b4220', s: 'e8e8e8', S: 'bdbdbd', k: 'b87333'};
const brushRows = {
	1: '...........ffF..',
	2: '..........fffF..',
	3: '.........fsSf...',
	4: '.........sSS....',
	5: '........kkS.....',
	6: '.......kk.......',
	7: '......hh........',
	8: '.....hh.........',
	9: '....hh..........',
	10: '...hh...........',
	11: '..Hh............',
	12: '.HH.............',
};
writeTexture('item', 'pollinator_brush', art('pollinator_brush', brushRows, {...BRUSH, f: 'e8e8e8', F: 'bdbdbd'}));
writeTexture('item', 'pollinator_brush_pollen', art('pollinator_brush_pollen', brushRows, {...BRUSH, f: 'f2d23c', F: 'd9a21b'}));

writeTexture('item', 'graft_shears', art('graft_shears', {
	2: '..........S.....',
	3: '.........SsS....',
	4: '........SsS.....',
	5: '.......SsS......',
	6: '......cSS..S....',
	7: '.....ccC..SsS...',
	8: '....cC.cCSsS....',
	9: '...cC...cSS.....',
	10: '...cC....c......',
	11: '....cC..cC......',
	12: '.....cccC.......',
}, {s: 'c8c8c8', S: '8f8f8f', c: 'c46a3a', C: '9c4f28'}));

writeTexture('item', 'seed_pouch', art('seed_pouch', {
	2: '......gGg.......',
	3: '.......g........',
	4: '......lLl.......',
	5: '.....lLLLl......',
	6: '....lLLLLLl.....',
	7: '...lLLLLLLLl....',
	8: '...lLLLLLLLl....',
	9: '...lLLLLLLLl....',
	10: '...llLLLLLll....',
	11: '....lllllll.....',
}, {l: '7a4f2a', L: 'a06a3a', g: '4a8f33', G: '6bbf4a'}));

writeTexture('item', 'mulch', art('mulch', {
	9: '......aBa.......',
	10: '....aBbAbBa.....',
	11: '...aBbaBbAba....',
	12: '..aBbAbBabBba...',
	13: '..abBabAbBaba...',
	14: '...aaabaaaba....',
}, {a: '4a3020', b: '5e3d25', B: '7a5230', A: '6b8a3a'}));

// Goal tag (design 4.9): a paper tag on a string, with a small flower drawn on it.
writeTexture('item', 'goal_tag', art('goal_tag', {
	1: '..........ss....',
	2: '.........s..s...',
	3: '........s....s..',
	4: '.......pPPs.....',
	5: '......pPPPPP....',
	6: '.....pPPrPPPP...',
	7: '....pPPrYrPPPP..',
	8: '...pPPPPrPPPPp..',
	9: '..pPPPPPgPPPp...',
	10: '..pPPPPggPPp....',
	11: '...pPPPPPPp.....',
	12: '....pPPPPp......',
	13: '.....pPPp.......',
	14: '......pp........',
}, {s: 'c8c8c8', p: 'c9b78a', P: 'f2ead2', r: 'e05a5a', Y: 'f5d02e', g: '4a8f33'}));

// Variety almanac (design 6.4): a green book with a flower on the cover.
writeTexture('item', 'almanac', art('almanac', {
	2: '...gggggggggp...',
	3: '..gGGGGGGGGgp...',
	4: '..gGGGrrGGGgp...',
	5: '..gGGrYrGGGgp...',
	6: '..gGGGrrGGGgp...',
	7: '..gGGGlGGGGgp...',
	8: '..gGGllGGGGgp...',
	9: '..gGGGlGGGGgp...',
	10: '..gGGGGGGGGgp...',
	11: '..gGGGGGGGGgp...',
	12: '..gGGGGGGGGgp...',
	13: '..ggggggggggp...',
	14: '...pppppppppp...',
}, {g: '2f6020', G: '4a8f33', p: 'f2ead2', r: 'e05a5a', Y: 'f5d02e', l: '8cc152'}));

// Magnifier (design 6.3): a copper ring with a glass lens and a wooden handle.
writeTexture('item', 'magnifier', art('magnifier', {
	1: '.....cccc.......',
	2: '....cbbbbc......',
	3: '...cbwbbbbc.....',
	4: '...cwbbbbbc.....',
	5: '...cbbbbbbc.....',
	6: '...cbbbbbbc.....',
	7: '....cbbbbc......',
	8: '.....ccccC......',
	9: '.........Ch.....',
	10: '..........hh....',
	11: '...........hh...',
	12: '............hH..',
	13: '.............HH.',
}, {c: 'c46a3a', C: '9c4f28', b: 'a9d6e8', w: 'eaf6fb', h: '8a5a2b', H: '6b4220'}));

// Breeding bed (design 5.1.3): a wooden planter with rows of sprouts on top.
const PLANK = {a: 'a07a4a', b: '8f6a3e', c: '7a5a34', d: '5e4428'};
writeTexture('block', 'breeding_bed_top', noise('breeding_bed_top', 31, (x, y, r) => {
	if (x === 0 || y === 0 || x === 15 || y === 15) return r < 0.5 ? PLANK.b : PLANK.c;
	if (x % 4 === 2 && (y % 5 === 2 || y % 5 === 3)) return y % 5 === 2 ? '6bbf4a' : '4a8f33';
	if (x % 4 === 3 && y % 5 === 2) return '5aa83f';
	return r < 0.3 ? '5b3d24' : r < 0.7 ? '52371f' : '6e4a2c';
}));
writeTexture('block', 'breeding_bed_side', noise('breeding_bed_side', 37, (x, y, r) => {
	if (y === 0) return PLANK.a;
	if (y === 1) return r < 0.5 ? '52371f' : '5b3d24';
	if (y % 5 === 1) return PLANK.d;
	if (x === 0 || x === 15) return PLANK.c;
	return r < 0.15 ? PLANK.c : r < 0.6 ? PLANK.b : PLANK.a;
}));

// Seed shelf (design 5.1.4): a cabinet of small drawers, each with a knob and a seed label.
writeTexture('block', 'seed_shelf_front', noise('seed_shelf_front', 41, (x, y, r) => {
	const row = y >= 1 && y <= 4 ? 0 : y >= 6 && y <= 9 ? 1 : y >= 11 && y <= 14 ? 2 : -1;
	const col = x >= 1 && x <= 6 ? 0 : x >= 9 && x <= 14 ? 1 : -1;
	if (row < 0 || col < 0) return r < 0.5 ? PLANK.d : PLANK.c;
	const top = [1, 6, 11][row];
	const left = col === 0 ? 1 : 9;
	if (y === top + 2 && (x === left + 2 || x === left + 3)) return '3a2a18';
	if (y === top + 1 && x >= left + 1 && x <= left + 4) return 'e8dcb8';
	return r < 0.2 ? PLANK.b : PLANK.a;
}));
writeTexture('block', 'seed_shelf_side', noise('seed_shelf_side', 43, (x, y, r) => {
	if (x === 0 || x === 15 || y === 0 || y === 15) return PLANK.d;
	if (y % 5 === 0) return PLANK.c;
	return r < 0.2 ? PLANK.c : r < 0.6 ? PLANK.b : PLANK.a;
}));
writeTexture('block', 'seed_shelf_top', noise('seed_shelf_top', 47, (x, y, r) => {
	if (x === 0 || x === 15 || y === 0 || y === 15) return PLANK.d;
	if (x % 5 === 0) return PLANK.c;
	return r < 0.2 ? PLANK.c : r < 0.6 ? PLANK.b : PLANK.a;
}));

// ---- block models

const SIZES = {small: 0.7, medium: 0.85, large: 1.0};

/** Two crossed planes (like minecraft:block/cross), scaled from the bottom middle; offset avoids z-fighting between layers. */
function cross(texture, scale, offset, tinted, lift = 0) {
	const half = 7.2 * scale;
	const h = 16 * scale + lift;
	const face = tinted ? {uv: [0, 0, 16, 16], texture, tintindex: 0} : {uv: [0, 0, 16, 16], texture};
	const rotation = {origin: [8, 8, 8], axis: 'y', angle: 45, rescale: true};
	const r = (v) => Math.round(v * 1000) / 1000;
	return [
		{from: [r(8 - half), lift, r(8 + offset)], to: [r(8 + half), r(h), r(8 + offset)], rotation, shade_direction_override: 'up', faces: {north: face, south: face}},
		{from: [r(8 + offset), lift, r(8 - half)], to: [r(8 + offset), r(h), r(8 + half)], rotation, shade_direction_override: 'up', faces: {west: face, east: face}},
	];
}

/** A model of crossed planes, one pair per layer. "lift" raises every layer (the flower shown on a display stand). */
function blockModel(name, particle, layers, lift = 0) {
	const textures = {particle};
	const elements = [];
	layers.forEach(([key, texture, scale, tinted], i) => {
		textures[key] = texture;
		elements.push(...cross('#' + key, scale, i * 0.02, tinted, lift));
	});
	writeJson(`models/block/${name}.json`, {ambientocclusion: false, textures, elements});
}

const T = (n) => `${NS}:block/${n}`;
const key = (stage, size, dbl, pic) => `double=${dbl},picotee=${pic},size=${size},stage=${stage}`;

blockModel('tulip_sprout', T('tulip_sprout'), [['sprout', T('tulip_sprout'), 0.85, false]]);
blockModel('tulip_withered', T('tulip_withered'), [['withered', T('tulip_withered'), 0.85, false]]);

/**
 * Models and blockstate of one strain's flower. Sprout, seed pod and withered are the tulip's. "center" is an untinted layer drawn
 * over the petals (the daisy's yellow eye). The "glow" property is not in the variant keys (it only sets the light level).
 */
function flowerModels(strain, center) {
	const variants = {};
	for (const [size, scale] of Object.entries(SIZES)) {
		blockModel(`${strain}_bud_${size}`, T(`${strain}_stem`), [['stem', T(`${strain}_stem`), scale, false], ['bud', T(`${strain}_bud`), scale, true]]);
		blockModel(`${strain}_seed_${size}`, T(`${strain}_stem`), [['stem', T(`${strain}_stem`), scale, false], ['pod', T('tulip_seed_pod'), scale, false]]);
		for (const form of ['single', 'double']) {
			for (const pattern of ['plain', 'picotee']) {
				const layers = [['stem', T(`${strain}_stem`), scale, false], ['petals', T(`${strain}_petals_${form}`), scale, true]];
				if (pattern === 'picotee') layers.push(['edge', T(`${strain}_picotee_${form}`), scale, false]);
				if (center) layers.push(['center', T(center), scale, false]);
				blockModel(`${strain}_bloom_${size}_${form}_${pattern}`, T(`${strain}_petals_${form}`), layers);
			}
		}
		for (const dbl of [false, true]) {
			for (const pic of [false, true]) {
				const form = dbl ? 'double' : 'single';
				const pattern = pic ? 'picotee' : 'plain';
				variants[key('sprout', size, dbl, pic)] = {model: `${NS}:block/tulip_sprout`};
				variants[key('bud', size, dbl, pic)] = {model: `${NS}:block/${strain}_bud_${size}`};
				variants[key('bloom', size, dbl, pic)] = {model: `${NS}:block/${strain}_bloom_${size}_${form}_${pattern}`};
				variants[key('seed', size, dbl, pic)] = {model: `${NS}:block/${strain}_seed_${size}`};
				variants[key('withered', size, dbl, pic)] = {model: `${NS}:block/tulip_withered`};
			}
		}
	}
	writeJson(`blockstates/${strain}.json`, {variants});
	// The same bloom (medium) lifted onto a display stand (design 7.5).
	for (const form of ['single', 'double']) {
		for (const pattern of ['plain', 'picotee']) {
			const layers = [['stem', T(`${strain}_stem`), SIZES.medium, false], ['petals', T(`${strain}_petals_${form}`), SIZES.medium, true]];
			if (pattern === 'picotee') layers.push(['edge', T(`${strain}_picotee_${form}`), SIZES.medium, false]);
			if (center) layers.push(['center', T(center), SIZES.medium, false]);
			blockModel(`stand_${strain}_${form}_${pattern}`, T(`${strain}_petals_${form}`), layers, STAND_TOP);
		}
	}
}
/** Height of the display stand's top plate (the shown flower stands on it). */
const STAND_TOP = 10;
flowerModels('tulip', null);
flowerModels('daisy', 'daisy_center');
flowerModels('bell', null);
flowerModels('rose', null);

/** A soil block, and the same with mulch spread on top (an overlay a little above the top face). */
function soilModels(name) {
	const textures = {top: T(`${name}_top`), side: T(`${name}_side`), bottom: 'minecraft:block/dirt'};
	writeJson(`models/block/${name}.json`, {parent: 'minecraft:block/cube_bottom_top', textures});
	const cube = {from: [0, 0, 0], to: [16, 16, 16], faces: {
		down: {uv: [0, 0, 16, 16], texture: '#bottom', cullface: 'down'},
		up: {uv: [0, 0, 16, 16], texture: '#top', cullface: 'up'},
		north: {uv: [0, 0, 16, 16], texture: '#side', cullface: 'north'},
		south: {uv: [0, 0, 16, 16], texture: '#side', cullface: 'south'},
		west: {uv: [0, 0, 16, 16], texture: '#side', cullface: 'west'},
		east: {uv: [0, 0, 16, 16], texture: '#side', cullface: 'east'},
	}};
	const mulch = {from: [0, 16, 0], to: [16, 16.05, 16], faces: {up: {uv: [0, 0, 16, 16], texture: '#mulch', cullface: 'up'}}};
	writeJson(`models/block/${name}_mulched.json`, {
		parent: 'minecraft:block/block',
		textures: {...textures, mulch: T('flowerbed_mulch'), particle: T(`${name}_side`)},
		elements: [cube, mulch],
	});
	const variants = {};
	for (let m = 0; m <= MULCH_BLOOMS; m++) variants[`mulch=${m}`] = {model: `${NS}:block/${name}${m > 0 ? '_mulched' : ''}`};
	writeJson(`blockstates/${name}.json`, {variants});
	writeJson(`items/${name}.json`, {model: {type: 'minecraft:model', model: `${NS}:block/${name}`}});
}

/** Must match GardenRules.MULCH_BLOOMS (the highest value of the soil's "mulch" property). */
const MULCH_BLOOMS = 3;
for (const name of ['flowerbed_soil', 'moist_flowerbed_soil', 'sandy_flowerbed_soil']) soilModels(name);

// Breeding bed: one model. Seed shelf: the drawers face the player who placed it (property "facing").
writeJson('models/block/breeding_bed.json', {parent: 'minecraft:block/cube_bottom_top',
	textures: {top: T('breeding_bed_top'), side: T('breeding_bed_side'), bottom: 'minecraft:block/spruce_planks'}});
writeJson('blockstates/breeding_bed.json', {variants: {'': {model: `${NS}:block/breeding_bed`}}});
writeJson('items/breeding_bed.json', {model: {type: 'minecraft:model', model: `${NS}:block/breeding_bed`}});
writeJson('models/block/seed_shelf.json', {parent: 'minecraft:block/orientable',
	textures: {top: T('seed_shelf_top'), front: T('seed_shelf_front'), side: T('seed_shelf_side')}});
const FACING_Y = {north: 0, east: 90, south: 180, west: 270};
const shelfVariants = {};
for (const [facing, y] of Object.entries(FACING_Y)) {
	shelfVariants[`facing=${facing}`] = y === 0 ? {model: `${NS}:block/seed_shelf`} : {model: `${NS}:block/seed_shelf`, y};
}
writeJson('blockstates/seed_shelf.json', {variants: shelfVariants});
writeJson('items/seed_shelf.json', {model: {type: 'minecraft:model', model: `${NS}:block/seed_shelf`}});

// Display stand (design 7.5): a wooden pedestal, plus the shown flower as a multipart.
function box(from, to, tex) {
	const faces = {};
	for (const d of ['down', 'up', 'north', 'south', 'west', 'east']) faces[d] = {texture: d === 'up' || d === 'down' ? '#top' : tex};
	return {from, to, faces};
}
writeJson('models/block/display_stand.json', {
	parent: 'minecraft:block/block',
	textures: {side: 'minecraft:block/stripped_spruce_log', top: 'minecraft:block/spruce_planks', particle: 'minecraft:block/spruce_planks'},
	elements: [box([3, 0, 3], [13, 2, 13], '#side'), box([6, 2, 6], [10, 8, 10], '#side'), box([4, 8, 4], [12, STAND_TOP, 12], '#side')],
});
const standParts = [{apply: {model: `${NS}:block/display_stand`}}];
for (const strain of ['tulip', 'daisy', 'bell', 'rose']) {
	for (const dbl of [false, true]) {
		for (const pic of [false, true]) {
			standParts.push({
				when: {shown: strain, double: String(dbl), picotee: String(pic)},
				apply: {model: `${NS}:block/stand_${strain}_${dbl ? 'double' : 'single'}_${pic ? 'picotee' : 'plain'}`},
			});
		}
	}
}
writeJson('blockstates/display_stand.json', {multipart: standParts});
writeJson('items/display_stand.json', {model: {type: 'minecraft:model', model: `${NS}:block/display_stand`}});

// Show sign (design 7.5): a post with a board that faces the player who placed it.
writeTexture('block', 'show_sign_front', art('show_sign_front', {
	0: 'pppppppppppppppp',
	1: 'pPPPPPPPPPPPPPPp',
	2: 'pPPPPPrrrPPPPPPp',
	3: 'pPPPPrYYYrPPPPPp',
	4: 'pPPPPrYoYrPPPPPp',
	5: 'pPPPPrYYYrPPPPPp',
	6: 'pPPPPPrrrPPPPPPp',
	7: 'pPPPPPrPrPPPPPPp',
	8: 'pPPPPrPPPrPPPPPp',
	9: 'pPPPPPPPPPPPPPPp',
	10: 'pPkkkkPkkkkkPPPp',
	11: 'pPPPPPPPPPPPPPPp',
	12: 'pPkkkPkkkkPkkPPp',
	13: 'pPPPPPPPPPPPPPPp',
	14: 'pPPPPPPPPPPPPPPp',
	15: 'pppppppppppppppp',
}, {p: '6b4a2b', P: 'e8d8b0', r: 'c03030', Y: 'f5c518', o: 'c08a00', k: '7a6a58'}));
writeJson('models/block/show_sign.json', {
	parent: 'minecraft:block/block',
	textures: {post: 'minecraft:block/stripped_spruce_log', front: T('show_sign_front'), edge: 'minecraft:block/spruce_planks',
		particle: 'minecraft:block/spruce_planks'},
	elements: [
		{from: [7, 0, 7], to: [9, 8, 9], faces: {north: {texture: '#post'}, south: {texture: '#post'}, west: {texture: '#post'}, east: {texture: '#post'},
			down: {texture: '#post'}, up: {texture: '#post'}}},
		{from: [1, 8, 7.5], to: [15, 16, 8.5], faces: {
			north: {uv: [0, 0, 16, 16], texture: '#front'}, south: {uv: [0, 0, 16, 16], texture: '#front'},
			west: {texture: '#edge'}, east: {texture: '#edge'}, up: {texture: '#edge'}, down: {texture: '#edge'}}},
	],
});
const signVariants = {};
for (const [facing, y] of Object.entries(FACING_Y)) signVariants[`facing=${facing}`] = y === 0 ? {model: `${NS}:block/show_sign`} : {model: `${NS}:block/show_sign`, y};
writeJson('blockstates/show_sign.json', {variants: signVariants});
writeJson('items/show_sign.json', {model: {type: 'minecraft:model', model: `${NS}:block/show_sign`}});

// Ribbons (design 7.5): a rosette with two tails, in the colour of the prize.
const ribbonRows = {
	1: '.....cCCCc......',
	2: '....cCwwwCc.....',
	3: '...cCwCCCwCc....',
	4: '...CwCcccCwC....',
	5: '...CwCcccCwC....',
	6: '...cCwCCCwCc....',
	7: '....cCwwwCc.....',
	8: '.....cCCCc......',
	9: '.....tT.Tt......',
	10: '....tT...Tt.....',
	11: '....tT...Tt.....',
	12: '...tT.....Tt....',
	13: '...tT.....Tt....',
	14: '..tt.......tt...',
};
for (const [name, c, C, t, T2] of [['gold', 'c08a00', 'f5c518', 'b02828', 'e04848'], ['silver', '8a8a9a', 'd0d0e0', '2850b0', '4878e0'],
	['bronze', '8a4a20', 'c47a3a', '2a7a3a', '48a858'], ['effort', '4a7aa8', '8ab8e0', '7a5aa8', 'a888d8']]) {
	writeTexture('item', `${name}_ribbon`, art(`${name}_ribbon`, ribbonRows, {c, C, w: 'ffffff', t, T: T2}));
}

// ---- item models

const FLOWER_TINT = [{type: `${NS}:flower_color`}];

function itemModel(name, layers, tinted) {
	const textures = {};
	layers.forEach((t, i) => (textures['layer' + i] = t));
	writeJson(`models/item/${name}.json`, {parent: 'minecraft:item/generated', textures});
	const model = {type: 'minecraft:model', model: `${NS}:item/${name}`};
	if (tinted) model.tints = FLOWER_TINT;
	writeJson(`items/${name}.json`, {model});
}

itemModel('tulip_plant', [`${NS}:item/tulip_plant_petals`, `${NS}:item/tulip_plant_base`], true);
itemModel('tulip_seeds', [`${NS}:item/tulip_seeds`], false);
for (const strain of ['daisy', 'bell', 'rose']) {
	const layers = [`${NS}:item/${strain}_plant_petals`, `${NS}:item/tulip_plant_base`];
	if (strain === 'daisy') layers.splice(1, 0, `${NS}:item/daisy_plant_center`);
	itemModel(`${strain}_plant`, layers, true);
	itemModel(`${strain}_seeds`, [`${NS}:item/${strain}_seeds`], false);
}
itemModel('sport_fertilizer', [`${NS}:item/sport_fertilizer`], false);
for (const name of ['gold', 'silver', 'bronze', 'effort']) itemModel(`${name}_ribbon`, [`${NS}:item/${name}_ribbon`], false);
// Cut flower: one item, a picture per strain chosen by "ak_garden:strain" (the strain of its variety key). Tulip when unknown.
const cutModels = {};
for (const strain of Object.keys(CUT)) {
	const layers = [`${NS}:item/cut_${strain}_petals`];
	if (strain === 'daisy') layers.push(`${NS}:item/daisy_plant_center`);
	layers.push(`${NS}:item/cut_${strain}_stem`);
	const textures = {};
	layers.forEach((t, i) => (textures['layer' + i] = t));
	writeJson(`models/item/cut_flower_${strain}.json`, {parent: 'minecraft:item/generated', textures});
	cutModels[strain] = {type: 'minecraft:model', model: `${NS}:item/cut_flower_${strain}`, tints: FLOWER_TINT};
}
writeJson('items/cut_flower.json', {model: {
	type: 'minecraft:select',
	property: `${NS}:strain`,
	cases: Object.entries(cutModels).filter(([s]) => s !== 'tulip').map(([s, model]) => ({when: s, model})),
	fallback: cutModels.tulip,
}});
itemModel('trowel', [`${NS}:item/trowel`], false);
itemModel('graft_shears', [`${NS}:item/graft_shears`], false);
// The brush shows pollen on its tip while it holds some (ak_garden:pollen).
writeJson('models/item/pollinator_brush.json', {parent: 'minecraft:item/handheld', textures: {layer0: `${NS}:item/pollinator_brush`}});
writeJson('models/item/pollinator_brush_pollen.json', {parent: 'minecraft:item/handheld', textures: {layer0: `${NS}:item/pollinator_brush_pollen`}});
writeJson('items/pollinator_brush.json', {model: {
	type: 'minecraft:condition',
	property: 'minecraft:has_component',
	component: `${NS}:pollen`,
	on_true: {type: 'minecraft:model', model: `${NS}:item/pollinator_brush_pollen`},
	on_false: {type: 'minecraft:model', model: `${NS}:item/pollinator_brush`},
}});
itemModel('seed_pouch', [`${NS}:item/seed_pouch`], false);
itemModel('mulch', [`${NS}:item/mulch`], false);
itemModel('goal_tag', [`${NS}:item/goal_tag`], false);
itemModel('almanac', [`${NS}:item/almanac`], false);
itemModel('magnifier', [`${NS}:item/magnifier`], false);

console.log('assets written to ' + ASSETS);
