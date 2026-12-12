// AK Garden Breeding: makes the textures, block models, blockstates and item models (design 5.4).
//   node tools/assets/gen.js
// Petals are drawn in gray and coloured by the tint (tintindex 0); stems and leaves are not tinted, except the leaf gloss (tintindex 1).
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
 * "top" the upper edge and the upper sides (cups), "bottom" the lower edge (hanging bells), "tips" the ends of thin rays (daisies),
 * "rim" the outer edge of a head seen from above.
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
		if (side === 'rim') edge = (up || down || sides) && Math.hypot(x - 7.5, y - 7.5) >= 4.5;
		else if (side === 'bottom') edge = down;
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

// ---- torchflower, pitcher plant, eyeblossom, cactus flower (design 4.2.3): the strongly shaped vanilla flowers. No head from above.

// A straight stem with a pair of leaves low down.
const torchflowerStem = art('torchflower_stem', {
	7: '.......g........',
	8: '.......g........',
	9: '.......g........',
	10: '....hl.g........',
	11: '.....lLg..hl....',
	12: '......Lg.hLd....',
	13: '.......gLLd.....',
	14: '.......gd.......',
	15: '.......g........',
}, GREEN);
const torchflowerBud = art('torchflower_bud', {
	4: '.......V........',
	5: '.......LM.......',
	6: '.......MN.......',
}, GRAY);
// A flame: one tall tongue, narrow at the foot.
const torchflowerSingle = art('torchflower_petals_single', {
	0: '.......W........',
	1: '.......VW.......',
	2: '......WVL.......',
	3: '......VLMN......',
	4: '.....WVLMN......',
	5: '.....VLMND......',
	6: '......MNDE......',
	7: '.......DE.......',
}, GRAY);
// A fuller flame of three tongues.
const torchflowerDouble = art('torchflower_petals_double', {
	0: '.......W........',
	1: '....W..VW..W....',
	2: '....VW.VL.WV....',
	3: '....VLWVLMLM....',
	4: '.....LVLMNMN....',
	5: '.....VLMNMND....',
	6: '......LMNDDE....',
	7: '.......NDE......',
}, GRAY);

// Broad leaves at the foot of the pitcher.
const pitcherStem = art('pitcher_stem', {
	9: '.......g........',
	10: '.......g........',
	11: '..hl...g...lh...',
	12: '..lLL..g..LLd...',
	13: '...lLLdgdLLd....',
	14: '....lLLgLLd.....',
	15: '.......g........',
}, GREEN);
const pitcherBud = art('pitcher_bud', {
	5: '.......VL.......',
	6: '.......LM.......',
	7: '.......MN.......',
	8: '.......ND.......',
}, GRAY);
// A pitcher: a vase with a flared lip and a little lid.
const pitcherSingle = art('pitcher_petals_single', {
	0: '.........WV.....',
	1: '........WVL.....',
	2: '.....VWLVLM.....',
	3: '......LMMN......',
	4: '......LMMN......',
	5: '.....VLMMND.....',
	6: '.....LMNNDD.....',
	7: '.....MNDDDE.....',
	8: '......NDDE......',
	9: '.......DE.......',
}, GRAY);
// Double: frilled petals round the lip.
const pitcherDouble = art('pitcher_petals_double', {
	0: '...W.....WV..W..',
	1: '...VW...WVL.WV..',
	2: '....VWVWVLMVL...',
	3: '.....VLMMNLM....',
	4: '......LMMN......',
	5: '.....VLMMND.....',
	6: '.....LMNNDD.....',
	7: '.....MNDDDE.....',
	8: '......NDDE......',
	9: '.......DE.......',
}, GRAY);

const eyeblossomStem = art('eyeblossom_stem', {
	9: '.......g........',
	10: '.......g........',
	11: '...hl..g..lh....',
	12: '....lL.g.Ld.....',
	13: '.....lLgLd......',
	14: '.......g........',
	15: '.......g........',
}, GREEN);
const eyeblossomBud = art('eyeblossom_bud', {
	5: '.......VL.......',
	6: '......VLMN......',
	7: '.......ND.......',
}, GRAY);
// Open petals around the eye (the eye is the untinted "eyeblossom_center" layer on top).
const eyeblossomSingle = art('eyeblossom_petals_single', {
	2: '......WVVW......',
	3: '....WVLLLLVW....',
	4: '...VLLMMMMLLV...',
	5: '...LMMMMMMMML...',
	6: '...MNMMMMMMNM...',
	7: '....NDNMMNDN....',
	8: '......DDDD......',
}, GRAY);
const eyeblossomDouble = art('eyeblossom_petals_double', {
	1: '.....WVWWVW.....',
	2: '...WVLVLLVLVW...',
	3: '..VLLMLLLLMLLV..',
	4: '..LMMMMMMMMMML..',
	5: '..MMNMMMMMMNMM..',
	6: '..NMNMMMMMMNMN..',
	7: '...DNDNMMNDND...',
	8: '.....DDDDDD.....',
}, GRAY);
const eyeblossomCenter = art('eyeblossom_center', {
	4: '.......oo.......',
	5: '......oOOo......',
	6: '......oOOo......',
	7: '.......oo.......',
}, {o: 'd0631a', O: 'ffa53a'});

// A small round cactus with spines; the flower sits on its top.
const cactusStem = art('cactus_stem', {
	8: '......hLLd......',
	9: '.....hLLgLd.....',
	10: '...k.lLgLLd.k...',
	11: '.....lLLgLd.....',
	12: '.....lLgLLd.....',
	13: '...k.lLLgLd.k...',
	14: '.....lLgLLd.....',
	15: '......lLLd......',
}, GREEN);
const cactusBud = art('cactus_bud', {
	5: '.......VL.......',
	6: '.......MN.......',
	7: '.......ND.......',
}, GRAY);
const cactusSingle = art('cactus_petals_single', {
	3: '.....W.WV.V.....',
	4: '.....VWVLVL.....',
	5: '.....LVLMLM.....',
	6: '......LMMN......',
	7: '.......ND.......',
}, GRAY);
const cactusDouble = art('cactus_petals_double', {
	2: '....W.W..V.V....',
	3: '....VWVWVLVL....',
	4: '....LVLVLMLM....',
	5: '.....LMLMNM.....',
	6: '......MNND......',
	7: '.......ND.......',
}, GRAY);

for (const [name, pic] of Object.entries({
	daisy_stem: daisyStem, daisy_bud: daisyBud, daisy_petals_single: daisySingle, daisy_petals_double: daisyDouble, daisy_center: daisyCenter,
	bell_stem: bellStem, bell_bud: bellBud, bell_petals_single: bellSingle, bell_petals_double: bellDouble,
	rose_stem: roseStem, rose_bud: roseBud, rose_petals_single: roseSingle, rose_petals_double: roseDouble,
	torchflower_stem: torchflowerStem, torchflower_bud: torchflowerBud,
	torchflower_petals_single: torchflowerSingle, torchflower_petals_double: torchflowerDouble,
	pitcher_stem: pitcherStem, pitcher_bud: pitcherBud, pitcher_petals_single: pitcherSingle, pitcher_petals_double: pitcherDouble,
	eyeblossom_stem: eyeblossomStem, eyeblossom_bud: eyeblossomBud, eyeblossom_petals_single: eyeblossomSingle,
	eyeblossom_petals_double: eyeblossomDouble, eyeblossom_center: eyeblossomCenter,
	cactus_stem: cactusStem, cactus_bud: cactusBud, cactus_petals_single: cactusSingle, cactus_petals_double: cactusDouble,
})) writeTexture('block', name, pic);
// The white edge (picotee) sits on the petal tips; bells hang down, so theirs is on the rim of the mouth.
for (const [strain, single, dbl, side] of [['daisy', daisySingle, daisyDouble, 'tips'], ['bell', bellSingle, bellDouble, 'bottom'],
	['rose', roseSingle, roseDouble, 'top'], ['torchflower', torchflowerSingle, torchflowerDouble, 'top'],
	['pitcher', pitcherSingle, pitcherDouble, 'top'], ['eyeblossom', eyeblossomSingle, eyeblossomDouble, 'top'],
	['cactus', cactusSingle, cactusDouble, 'top']]) {
	writeTexture('block', `${strain}_picotee_single`, picotee(single, side));
	writeTexture('block', `${strain}_picotee_double`, picotee(dbl, side));
}

// ---- the head seen from above (design 5.4): crossed planes look like thin lines from above, so blooms get a flat head too.
// Drawn from a shape formula in the same seven grays (lit from the upper left). Bells hang down and have none.

const SHADES = ['E', 'D', 'N', 'M', 'L', 'V', 'W'];

/** A 16x16 picture from fn(r, t, dx, dy) around the middle: a brightness 0..1, or null for transparent. */
function radial(fn) {
	const pixels = [];
	for (let y = 0; y < 16; y++) {
		const row = [];
		for (let x = 0; x < 16; x++) {
			const dx = x - 7.5, dy = y - 7.5;
			const v = fn(Math.hypot(dx, dy), Math.atan2(dy, dx), dx, dy);
			if (v == null) row.push(CLEAR);
			else row.push(hex(GRAY[SHADES[Math.max(0, Math.min(6, Math.round((v - 0.06 * (dx + dy) / 7) * 6)))]]));
		}
		pixels.push(row);
	}
	return pixels;
}

const TOP_HEADS = {
	// Six petals around a deep cup, with the seams between the outer petals.
	tulip_single: (r, t) => {
		const R = 6.6 + 0.8 * Math.cos(6 * t);
		if (r > R) return null;
		let v = 0.15 + 0.85 * Math.pow(r / R, 0.7);
		if (r > 1.5 && Math.abs(Math.sin(3 * t)) < 0.18) v -= 0.3;
		return v;
	},
	// Ruffled, layered petals winding around the middle.
	tulip_double: (r, t) => {
		const R = 7.2 + 0.45 * Math.cos(8 * t);
		if (r > R) return null;
		return 0.3 + 0.55 * (r / R) + 0.18 * Math.cos(5 * t + r * 1.1);
	},
	// Twelve rays that narrow to their tips (the yellow eye is a separate untinted layer).
	daisy_single: (r, t) => {
		if (r > 7.4) return null;
		if (r > 2.4 && Math.cos(12 * t) < -0.1 + 0.75 * Math.pow(r / 7.4, 2)) return null;
		return 0.5 + 0.45 * (r / 7.4) + 0.12 * Math.sin(12 * t);
	},
	// Two rings of rays, the inner ring full.
	daisy_double: (r, t) => {
		if (r > 7.5) return null;
		if (r > 4.6 && Math.cos(16 * t) < -0.35 + 0.9 * Math.pow(r / 7.5, 2)) return null;
		return 0.45 + 0.45 * (r / 7.5) + 0.12 * Math.sin(16 * t + (r < 4.6 ? 1.5 : 0));
	},
	// Five rounded petals around a darker heart.
	rose_single: (r, t) => {
		const lobe = Math.abs(Math.cos(2.5 * t));
		const R = 5.9 + 1.4 * lobe;
		if (r > R) return null;
		if (r < 1.6) return 0.05;
		return 0.3 + 0.65 * (r / R) - (r > 2 && lobe < 0.2 ? 0.25 : 0);
	},
	// A full rose: petals wound in a spiral.
	rose_double: (r, t) => {
		const R = 7.0 + 0.45 * Math.cos(7 * t);
		if (r > R) return null;
		if (r < 1.2) return 0.1;
		return 0.45 + 0.3 * (r / R) + 0.25 * Math.cos(2 * Math.PI * r / 2.4 + t);
	},
};
for (const [name, fn] of Object.entries(TOP_HEADS)) {
	const [strain, form] = name.split('_');
	const pic = radial(fn);
	writeTexture('block', `${strain}_top_${form}`, pic);
	writeTexture('block', `${strain}_top_picotee_${form}`, picotee(pic, 'rim'));
}
// The daisy's yellow eye seen from above, lit from the upper left.
writeTexture('block', 'daisy_top_center', (() => {
	const pixels = [];
	for (let y = 0; y < 16; y++) {
		const row = [];
		for (let x = 0; x < 16; x++) {
			const dx = x - 7.5, dy = y - 7.5, r = Math.hypot(dx, dy);
			if (r > 2.4) row.push(CLEAR);
			else row.push(hex(CENTER[r > 2 ? 'b' : dx + dy < -1 ? 'y' : dx + dy < 1 ? 'Y' : 'o']));
		}
		pixels.push(row);
	}
	return pixels;
})());

/**
 * Where the head sits (design 5.4): "row" is the picture row of the cross planes it lines up with, "width" its size in the
 * model at full scale (one picture pixel of the crossed planes is about 1.27 model units wide).
 */
const HEADS = {
	tulip: {single: {row: 3.5, width: 7.5}, double: {row: 2.5, width: 11}},
	daisy: {single: {row: 4.5, width: 12}, double: {row: 4.5, width: 13}},
	rose: {single: {row: 3.5, width: 10}, double: {row: 2.5, width: 11}},
};

// Leaf gloss (design 4.5.3・5.4): white dots over every other pixel of the leaves' middle green, on its own layer (tintindex 1). The tint is that green
// (the dots vanish) unless the flower is well suited, when it is a pale shine. Must match LeafGloss.LEAF / GLOSS in the client.
const GLOSS_UNDER = hex(GREEN.L);
function glossOf(pixels) {
	return pixels.map((row, y) => row.map((p, x) => ((x + y) % 2 === 0 && p[3] > 0 && p[0] === GLOSS_UNDER[0] && p[1] === GLOSS_UNDER[1]
		&& p[2] === GLOSS_UNDER[2] ? [255, 255, 255, 255] : CLEAR)));
}
// A cut flower stuck in the ground (design 5.1.5): the strain's stem without its leaves, so it is not taken for a growing flower.
const STEM_ONLY = [hex(GREEN.g), hex(GREEN.k)];
function leafless(pixels) {
	return pixels.map((row) => row.map((p) => (p[3] > 0 && STEM_ONLY.some((c) => c[0] === p[0] && c[1] === p[1] && c[2] === p[2]) ? p : CLEAR)));
}
/** The flower strains (ModStrains, without the crops) and their single bloom and stem. */
const FLOWERS = {
	tulip: [tulipSingle, tulipStem], daisy: [daisySingle, daisyStem], bell: [bellSingle, bellStem], rose: [roseSingle, roseStem],
	torchflower: [torchflowerSingle, torchflowerStem], pitcher: [pitcherSingle, pitcherStem],
	eyeblossom: [eyeblossomSingle, eyeblossomStem], cactus: [cactusSingle, cactusStem],
};
/** Untinted layers drawn over the petals (the daisy's yellow eye, the eyeblossom's orange eye). */
const CENTERS = {daisy: daisyCenter, eyeblossom: eyeblossomCenter};
for (const [strain, [, stem]] of Object.entries(FLOWERS)) {
	writeTexture('block', `${strain}_stem_gloss`, glossOf(stem));
	writeTexture('block', `${strain}_cut_stem`, leafless(stem));
}

// Item pictures are separate files on the item atlas: an item model may not mix the block and item atlases (26.x).
for (const [strain, [pic]] of Object.entries(FLOWERS)) writeTexture('item', `${strain}_plant_petals`, pic);
for (const [strain, pic] of Object.entries(CENTERS)) writeTexture('item', `${strain}_plant_center`, pic);
// Cut flowers: each strain's single bloom on its own stem (the item model picks it by the strain of ak_garden:variety).
const CUT = FLOWERS;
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
writeTexture('item', 'torchflower_seeds', art('torchflower_seeds', SEED_ROWS, {b: '7a5a2a', B: 'c08a3a'}));
writeTexture('item', 'pitcher_seeds', art('pitcher_seeds', SEED_ROWS, {b: '2f5a5e', B: '4f8a8a'}));
writeTexture('item', 'eyeblossom_seeds', art('eyeblossom_seeds', SEED_ROWS, {b: '4a4a52', B: 'd07a2a'}));
writeTexture('item', 'cactus_seeds', art('cactus_seeds', SEED_ROWS, {b: '2a2a2a', B: '5a5048'}));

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

// Seed pouch (design 5.2・5.4): a leather pouch tied with a green cord, flat when empty and bulging when full (bundle/fullness).
// While a seed is picked in the inventory it opens like the bundle: the back, the picked seed, then the front.
const POUCH = {l: '7a4f2a', L: 'a06a3a', H: 'c08452', g: '4a8f33', G: '6bbf4a', k: '3a2412', d: '5e3a1e', s: 'd8c49a', b: '8a6a3a', B: 'b08a50'};
writeTexture('item', 'seed_pouch', art('seed_pouch', {
	3: '......gGg.......',
	4: '.......g........',
	5: '......lLl.......',
	6: '.....lLLLl......',
	7: '.....lLHLl......',
	8: '....lLHLLLl.....',
	9: '....lLLLLLl.....',
	10: '....lLLLLLl.....',
	11: '....llLLLll.....',
	12: '.....lllll......',
}, POUCH));
writeTexture('item', 'seed_pouch_some', art('seed_pouch_some', {
	2: '......gGg.......',
	3: '.......g........',
	4: '......lLl.......',
	5: '.....lLLLl......',
	6: '....lLHLLLl.....',
	7: '...lLHLLLLLl....',
	8: '...lLLLLsLLl....',
	9: '...lLLLsLLLl....',
	10: '...llLLLLLll....',
	11: '....lllllll.....',
}, POUCH));
writeTexture('item', 'seed_pouch_full', art('seed_pouch_full', {
	1: '......bBb.......',
	2: '.....BgGgb......',
	3: '.......g........',
	4: '.....lLLLl......',
	5: '....lLLLLLl.....',
	6: '...lLHLLLLLl....',
	7: '..lLHLLLLLLLl...',
	8: '..lLHLLLLsLLl...',
	9: '..lLLLLLsLLLl...',
	10: '..lLLLLLLLLLl...',
	11: '..llLLLLLLLll...',
	12: '...lllllllll....',
}, POUCH));
writeTexture('item', 'seed_pouch_open_back', art('seed_pouch_open_back', {
	3: '....dlllllld....',
	4: '...lkkkkkkkkl...',
	5: '...lkkkkkkkkl...',
	6: '...lkkkkkkkkl...',
	7: '...lLLLLLLLLl...',
	8: '...lLLLLLLLLl...',
	9: '...lLLLLLLLLl...',
	10: '...lLLLLLLLLl...',
	11: '...llLLLLLLll...',
	12: '....llllllll....',
}, POUCH));
writeTexture('item', 'seed_pouch_open_front', art('seed_pouch_open_front', {
	7: '..gddddddddddg..',
	8: '...lLHLLLLLLl...',
	9: '...lLHLLLsLLl...',
	10: '...lLLLLsLLLl...',
	11: '...llLLLLLLll...',
	12: '....llllllll....',
}, POUCH));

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

const round3 = (v) => Math.round(v * 1000) / 1000;

/** A face; "tint" is false (not tinted), true (tintindex 0) or the tint index. */
function face(texture, tint) {
	if (tint === false || tint == null) return {uv: [0, 0, 16, 16], texture};
	return {uv: [0, 0, 16, 16], texture, tintindex: tint === true ? 0 : tint};
}

/**
 * Two crossed planes (like minecraft:block/cross), scaled from the bottom middle; offset avoids z-fighting between layers.
 * An upper layer (offset > 0) is put on both sides of the planes, so it is in front of the lower layers from every side.
 */
function cross(texture, scale, offset, tint, lift = 0) {
	const half = 7.2 * scale;
	const h = 16 * scale + lift;
	const f = face(texture, tint);
	const rotation = {origin: [8, 8, 8], axis: 'y', angle: 45, rescale: true};
	const r = round3;
	const elements = [];
	for (const o of offset === 0 ? [0] : [offset, -offset]) {
		elements.push(
			{from: [r(8 - half), lift, r(8 + o)], to: [r(8 + half), r(h), r(8 + o)], rotation, shade_direction_override: 'up', faces: {north: f, south: f}},
			{from: [r(8 + o), lift, r(8 - half)], to: [r(8 + o), r(h), r(8 + half)], rotation, shade_direction_override: 'up', faces: {west: f, east: f}});
	}
	return elements;
}

/** The flat head seen from above (HEADS): a level square at the height of picture row head.row, seen from above and below. */
function topHead(texture, scale, head, tint, lift, offset) {
	const w = head.width * scale / 2;
	const y = round3(lift + scale * (16 - head.row) + offset);
	const f = face(texture, tint);
	return {from: [round3(8 - w), y, round3(8 - w)], to: [round3(8 + w), y, round3(8 + w)], shade_direction_override: 'up', faces: {up: f, down: f}};
}

/**
 * A model of layers: crossed planes, or a flat head when the layer has a head (the 5th item). "lift" raises every layer (the flower
 * shown on a display stand). Layer: [texture key, texture, scale, tint, head].
 */
function blockModel(name, particle, layers, lift = 0) {
	const textures = {particle};
	const elements = [];
	let heads = 0;
	layers.forEach(([key, texture, scale, tint, head], i) => {
		textures[key] = texture;
		if (head) elements.push(topHead('#' + key, scale, head, tint, lift, 0.02 * heads++));
		else elements.push(...cross('#' + key, scale, i * 0.02, tint, lift));
	});
	writeJson(`models/block/${name}.json`, {ambientocclusion: false, textures, elements});
}

/**
 * The layers of an open bloom: stem (with its gloss layer unless it is a cut stem), petals, white edge, the daisy's eye, then the
 * head seen from above with its own edge and eye.
 */
function bloomLayers(strain, form, pattern, scale, center, stem) {
	const layers = [['stem', T(stem), scale, false]];
	if (stem === `${strain}_stem`) layers.push(['gloss', T(`${strain}_stem_gloss`), scale, 1]);
	layers.push(['petals', T(`${strain}_petals_${form}`), scale, true]);
	if (pattern === 'picotee') layers.push(['edge', T(`${strain}_picotee_${form}`), scale, false]);
	if (center) layers.push(['center', T(center), scale, false]);
	const head = HEADS[strain] && HEADS[strain][form];
	if (head) {
		layers.push(['top', T(`${strain}_top_${form}`), scale, true, head]);
		if (pattern === 'picotee') layers.push(['top_edge', T(`${strain}_top_picotee_${form}`), scale, false, head]);
		if (center) layers.push(['top_center', T('daisy_top_center'), scale, false, head]);
	}
	return layers;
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
	const stuckVariants = {};
	for (const [size, scale] of Object.entries(SIZES)) {
		const stem = [['stem', T(`${strain}_stem`), scale, false], ['gloss', T(`${strain}_stem_gloss`), scale, 1]];
		blockModel(`${strain}_bud_${size}`, T(`${strain}_stem`), [...stem, ['bud', T(`${strain}_bud`), scale, true]]);
		blockModel(`${strain}_seed_${size}`, T(`${strain}_stem`), [...stem, ['pod', T('tulip_seed_pod'), scale, false]]);
		for (const form of ['single', 'double']) {
			for (const pattern of ['plain', 'picotee']) {
				blockModel(`${strain}_bloom_${size}_${form}_${pattern}`, T(`${strain}_petals_${form}`),
					bloomLayers(strain, form, pattern, scale, center, `${strain}_stem`));
				// The same bloom on a leafless stem, stuck in the ground (design 5.1.5).
				blockModel(`stuck_${strain}_${size}_${form}_${pattern}`, T(`${strain}_petals_${form}`),
					bloomLayers(strain, form, pattern, scale, center, `${strain}_cut_stem`));
				stuckVariants[`double=${form === 'double'},picotee=${pattern === 'picotee'},size=${size}`] =
					{model: `${NS}:block/stuck_${strain}_${size}_${form}_${pattern}`};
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
	// "glow" only sets the light level, so it is left out of the keys.
	writeJson(`blockstates/stuck_${strain}.json`, {variants: stuckVariants});
	// The same bloom (medium) lifted onto a display stand (design 7.5).
	for (const form of ['single', 'double']) {
		for (const pattern of ['plain', 'picotee']) {
			blockModel(`stand_${strain}_${form}_${pattern}`, T(`${strain}_petals_${form}`),
				bloomLayers(strain, form, pattern, SIZES.medium, center, `${strain}_stem`), STAND_TOP);
		}
	}
}
/** Height of the display stand's top plate (the shown flower stands on it). */
const STAND_TOP = 10;
for (const strain of Object.keys(FLOWERS)) flowerModels(strain, CENTERS[strain] ? `${strain}_center` : null);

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
for (const strain of Object.keys(FLOWERS)) {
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

// No-cross tag (design 5.6): a thin stake with a small white tag that shows a flower crossed out in red.
writeTexture('block', 'no_cross_tag_front', art('no_cross_tag_front', {
	0: 'kkkkkkkkkkkkkkkk',
	1: 'kWWWWWWWWWWWWWWk',
	2: 'kWWWWrrrrrrWWWWk',
	3: 'kWWWrrWWWWrrWWWk',
	4: 'kWWrrWWyyWWrrWWk',
	5: 'kWWrWWyoyyWrrWWk',
	6: 'kWrWWWyyyrWWWrWk',
	7: 'kWrWWWWgrWWWWrWk',
	8: 'kWrWWWWrgWWWWrWk',
	9: 'kWrWWWrWgWWWWrWk',
	10: 'kWWrWrWWgWWWrWWk',
	11: 'kWWrrWWggWWrrWWk',
	12: 'kWWWrrWWWWrrWWWk',
	13: 'kWWWWrrrrrrWWWWk',
	14: 'kWWWWWWWWWWWWWWk',
	15: 'kkkkkkkkkkkkkkkk',
}, {k: '7a6a58', W: 'f4efe2', r: 'c83030', y: 'f0b8c8', o: 'f5c518', g: '4a8a3a'}));
writeJson('models/block/no_cross_tag.json', {
	parent: 'minecraft:block/block',
	textures: {post: 'minecraft:block/stripped_spruce_log', front: T('no_cross_tag_front'), particle: T('no_cross_tag_front')},
	elements: [
		{from: [7.5, 0, 7.5], to: [8.5, 9, 8.5], faces: {north: {texture: '#post'}, south: {texture: '#post'}, west: {texture: '#post'},
			east: {texture: '#post'}, down: {texture: '#post'}, up: {texture: '#post'}}},
		{from: [4.5, 8, 7.75], to: [11.5, 14, 8.25], faces: {
			north: {uv: [0, 0, 16, 16], texture: '#front'}, south: {uv: [0, 0, 16, 16], texture: '#front'},
			west: {uv: [0, 0, 1, 16], texture: '#front'}, east: {uv: [0, 0, 1, 16], texture: '#front'},
			up: {uv: [0, 0, 16, 1], texture: '#front'}, down: {uv: [0, 15, 16, 16], texture: '#front'}}},
	],
});
const noCrossVariants = {};
for (const [facing, y] of Object.entries(FACING_Y)) noCrossVariants[`facing=${facing}`] = y === 0 ? {model: `${NS}:block/no_cross_tag`} : {model: `${NS}:block/no_cross_tag`, y};
writeJson('blockstates/no_cross_tag.json', {variants: noCrossVariants});
writeTexture('item', 'no_cross_tag', art('no_cross_tag_item', {
	2: '.....kkkkkkk....',
	3: '....kWWrrrWWk...',
	4: '....kWrWyWrWk...',
	5: '....krWyoyWrk...',
	6: '....krWWgrWrk...',
	7: '....krWWrWWrk...',
	8: '....kWrrgWrWk...',
	9: '....kWWrrrWWk...',
	10: '.....kkkkkkk....',
	11: '........s.......',
	12: '........s.......',
	13: '........s.......',
	14: '........s.......',
	15: '........s.......',
}, {k: '7a6a58', W: 'f4efe2', r: 'c83030', y: 'f0b8c8', o: 'f5c518', g: '4a8a3a', s: 'a88a5a'}));
writeJson('models/item/no_cross_tag.json', {parent: 'minecraft:item/generated', textures: {layer0: `${NS}:item/no_cross_tag`}});
writeJson('items/no_cross_tag.json', {model: {type: 'minecraft:model', model: `${NS}:item/no_cross_tag`}});

// Ribbons (design 5.4・7.5): a pleated rosette with two notched tails, in the colours of the prize. The theme section's ribbon has a
// white disc in the middle with the theme's emblem on its own layer, tinted with the theme's colour (ak_garden:ribbon_color).
const RIBBON_CX = 7, RIBBON_CY = 6, DISC = 3.3, RING = 5.8;
function rosette(colors, disc) {
	const hexOf = (c) => hex(c);
	const pixels = [];
	for (let y = 0; y < 16; y++) {
		const row = [];
		for (let x = 0; x < 16; x++) {
			const dx = x - RIBBON_CX, dy = y - RIBBON_CY, r = Math.hypot(dx, dy);
			if (r <= DISC) {
				if (disc === 'white') row.push(hexOf(r > 2.6 ? 'e2dccb' : dx + dy < -1 ? 'ffffff' : 'f6f1e4'));
				else row.push(hexOf(dx + dy < -2 && r < 2.6 ? 'ffffff' : r > 2.6 ? colors.c : colors.C));
			} else if (r <= RING) {
				const pleat = Math.floor((Math.atan2(dy, dx) + Math.PI) / (2 * Math.PI) * 16) % 2;
				row.push(hexOf(r > 5.0 ? colors.c : pleat ? colors.C : colors.m));
			} else {
				row.push(CLEAR);
			}
		}
		pixels.push(row);
	}
	// Tails hang from under the rosette, outward; the outer pixel is longer (the notch).
	for (let y = 10; y < 16; y++) {
		const step = Math.round((y - 10) * 0.45);
		const left = 5 - step, right = 8 + step;
		const put = (x, c) => { if (pixels[y][x][3] === 0) pixels[y][x] = hex(c); };
		if (y < 15) { put(left + 1, colors.T); put(right, colors.T); }
		put(left, colors.t); put(right + 1, colors.t);
	}
	return pixels;
}
const RIBBON_COLORS = {
	gold: {c: 'b07c00', m: 'e0aa10', C: 'f8d44a', t: 'a02424', T: 'd84444'},
	silver: {c: '7a7a8c', m: 'b4b4c6', C: 'dcdcea', t: '24489c', T: '4472d4'},
	bronze: {c: '7a4018', m: 'a8622c', C: 'cc8448', t: '24703a', T: '44a056'},
	effort: {c: '3e6c98', m: '6c9cc8', C: '96c2e8', t: '6c4e9c', T: '9c7ccc'},
};
for (const [name, colors] of Object.entries(RIBBON_COLORS)) {
	writeTexture('item', `${name}_ribbon`, rosette(colors, 'prize'));
	writeTexture('item', `${name}_ribbon_theme`, rosette(colors, 'white'));
}
// The theme emblems (design 7.5、core/show/ThemeEmblem): 5x5 marks in the middle of the disc, drawn white and tinted.
// Must match ThemeEmblem's ids.
const EMBLEMS = {
	flower: ['..X..', '.XXX.', 'XX.XX', '.XXX.', '..X..'],
	double: ['.XXX.', 'XX.XX', 'X.X.X', 'XX.XX', '.XXX.'],
	picotee: ['.XXX.', 'X...X', 'X...X', 'X...X', '.XXX.'],
	large: ['.XXX.', 'XXXXX', 'XXXXX', 'XXXXX', '.XXX.'],
	small: ['.....', '..X..', '.XXX.', '..X..', '.....'],
	sun: ['X.X.X', '.XXX.', 'XXXXX', '.XXX.', 'X.X.X'],
	snow: ['X.X.X', '.X.X.', 'XX.XX', '.X.X.', 'X.X.X'],
	drop: ['..X..', '.XXX.', '.XXX.', 'XXXXX', '.XXX.'],
	moon: ['.XXX.', 'XX...', 'XX...', 'XX...', '.XXX.'],
	leaf: ['...XX', '..XXX', '.XXX.', 'XXX..', 'X....'],
};
for (const [name, rows] of Object.entries(EMBLEMS)) {
	const lines = {};
	rows.forEach((row, i) => (lines[RIBBON_CY - 2 + i] = '.'.repeat(RIBBON_CX - 2) + row + '.'.repeat(16 - RIBBON_CX - 3)));
	writeTexture('item', `ribbon_emblem_${name}`, art(`ribbon_emblem_${name}`, lines, {X: 'ffffff'}));
}

// Trophies (design 5.4・7.5): a dark wooden base with a gold plaque, and a gold cup. One a division: the single plant's cup holds one
// flower, the garden's wide bowl three, and the theme's cup has a gold star.
writeTexture('block', 'trophy_plaque', noise('trophy_plaque', 53, (x, y, r) => {
	if (y < 6 || y > 9 || x < 4 || x > 11) return r < 0.5 ? '3e2a17' : '4a3220';
	if (y === 6 || y === 9 || x === 4 || x === 11) return 'd9a521';
	return (x === 6 || x === 9) && (y === 7 || y === 8) ? 'f5d24a' : '2a1d10';
}));
writeTexture('block', 'trophy_star', art('trophy_star', {
	3: '.......y........',
	4: '.......y........',
	5: '......yYy.......',
	6: '..yyyyYYYyyyy...',
	7: '....yYYwYYy.....',
	8: '.....yYYYy......',
	9: '.....yYyYy......',
	10: '....yYy.yYy.....',
	11: '....yy...yy.....',
}, {y: 'c8901a', Y: 'f5c518', w: 'fff6c0'}));
const GOLD = 'minecraft:block/gold_block';
const WOOD = 'minecraft:block/dark_oak_planks';
function cuboid(from, to, textures) {
	const faces = {};
	for (const d of ['down', 'up', 'north', 'south', 'west', 'east']) faces[d] = {texture: textures[d] || textures.all};
	return {from, to, faces};
}
/** A small vanilla flower (crossed planes) standing at x, z from height y. */
function smallFlower(texture, x, z, y, size) {
	const half = size / 2;
	const rotation = {origin: [x, y, z], axis: 'y', angle: 45, rescale: false};
	const f = {uv: [0, 0, 16, 16], texture};
	return [
		{from: [x - half, y, z], to: [x + half, y + size, z], rotation, shade_direction_override: 'up', faces: {north: f, south: f}},
		{from: [x, y, z - half], to: [x, y + size, z + half], rotation, shade_direction_override: 'up', faces: {west: f, east: f}},
	];
}
const trophyBase = [
	cuboid([3, 0, 3], [13, 2, 13], {all: '#wood'}),
	{...cuboid([4, 2, 4], [12, 6, 12], {all: '#wood'}), faces: {
		down: {texture: '#wood'}, up: {texture: '#wood'}, west: {texture: '#wood'}, east: {texture: '#wood'}, south: {texture: '#wood'},
		north: {uv: [4, 6, 12, 10], texture: '#plaque'}}},
	cuboid([7, 6, 7], [9, 8, 9], {all: '#gold'}),
];
const cup = [
	cuboid([5.5, 8, 5.5], [10.5, 9, 10.5], {all: '#gold'}),
	cuboid([5, 9, 5], [11, 13, 11], {all: '#gold'}),
	cuboid([4, 10, 7.5], [5, 12, 8.5], {all: '#gold'}),
	cuboid([11, 10, 7.5], [12, 12, 8.5], {all: '#gold'}),
];
const TROPHIES = {
	single: [...trophyBase, ...cup, ...smallFlower('#poppy', 8, 8, 12.5, 6)],
	garden: [...trophyBase, cuboid([6, 8, 6], [10, 9, 10], {all: '#gold'}), cuboid([3.5, 9, 3.5], [12.5, 11, 12.5], {all: '#gold'}),
		...smallFlower('#poppy', 6.5, 7, 10.5, 5.5), ...smallFlower('#dandelion', 9.5, 7.5, 10.5, 5), ...smallFlower('#cornflower', 8, 10, 10.5, 5)],
	theme: [...trophyBase, ...cup, ...smallFlower('#star', 8, 8, 12.5, 6)],
	// The bouquet section: a gold vase holding five flowers
	bouquet: [...trophyBase, cuboid([6, 8, 6], [10, 11, 10], {all: '#gold'}), cuboid([6.5, 11, 6.5], [9.5, 12, 9.5], {all: '#gold'}),
		...smallFlower('#poppy', 8, 8, 12, 5), ...smallFlower('#dandelion', 6.5, 7, 11.5, 4.5), ...smallFlower('#cornflower', 9.5, 7.5, 11.5, 4.5),
		...smallFlower('#allium', 7, 9.5, 11.5, 4.5), ...smallFlower('#azure_bluet', 9.5, 9.5, 11.5, 4)],
};
for (const [division, elements] of Object.entries(TROPHIES)) {
	writeJson(`models/block/${division}_trophy.json`, {
		parent: 'minecraft:block/block',
		textures: {wood: WOOD, gold: GOLD, plaque: T('trophy_plaque'), poppy: 'minecraft:block/poppy', dandelion: 'minecraft:block/dandelion',
			cornflower: 'minecraft:block/cornflower', allium: 'minecraft:block/allium', azure_bluet: 'minecraft:block/azure_bluet',
			star: T('trophy_star'), particle: GOLD},
		elements,
	});
	const variants = {};
	for (const [facing, y] of Object.entries(FACING_Y)) variants[`facing=${facing}`] = y === 0 ? {model: `${NS}:block/${division}_trophy`} : {model: `${NS}:block/${division}_trophy`, y};
	writeJson(`blockstates/${division}_trophy.json`, {variants});
	writeJson(`items/${division}_trophy.json`, {model: {type: 'minecraft:model', model: `${NS}:block/${division}_trophy`}});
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
for (const strain of Object.keys(FLOWERS).filter((s) => s !== 'tulip')) {
	const layers = [`${NS}:item/${strain}_plant_petals`, `${NS}:item/tulip_plant_base`];
	if (CENTERS[strain]) layers.splice(1, 0, `${NS}:item/${strain}_plant_center`);
	itemModel(`${strain}_plant`, layers, true);
	itemModel(`${strain}_seeds`, [`${NS}:item/${strain}_seeds`], false);
}
itemModel('sport_fertilizer', [`${NS}:item/sport_fertilizer`], false);
// Ribbons: the theme section's ribbon picks its emblem by "ak_garden:ribbon_emblem" (ak_garden:ribbon's emblem); the emblem layer
// (tintindex 1) is tinted with the theme's colour. Other ribbons have no emblem and fall back to the plain rosette.
for (const name of Object.keys(RIBBON_COLORS)) {
	writeJson(`models/item/${name}_ribbon.json`, {parent: 'minecraft:item/generated', textures: {layer0: `${NS}:item/${name}_ribbon`}});
	const cases = [];
	for (const emblem of Object.keys(EMBLEMS)) {
		writeJson(`models/item/${name}_ribbon_${emblem}.json`, {parent: 'minecraft:item/generated',
			textures: {layer0: `${NS}:item/${name}_ribbon_theme`, layer1: `${NS}:item/ribbon_emblem_${emblem}`}});
		cases.push({when: emblem, model: {type: 'minecraft:model', model: `${NS}:item/${name}_ribbon_${emblem}`,
			tints: [{type: 'minecraft:constant', value: -1}, {type: `${NS}:ribbon_color`}]}});
	}
	writeJson(`items/${name}_ribbon.json`, {model: {
		type: 'minecraft:select',
		property: `${NS}:ribbon_emblem`,
		cases,
		fallback: {type: 'minecraft:model', model: `${NS}:item/${name}_ribbon`},
	}});
}
// Cut flower: one item, a picture per strain chosen by "ak_garden:strain" (the strain of its variety key). Tulip when unknown.
const cutModels = {};
for (const strain of Object.keys(CUT)) {
	const layers = [`${NS}:item/cut_${strain}_petals`];
	if (CENTERS[strain]) layers.push(`${NS}:item/${strain}_plant_center`);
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
// Seed pouch: three pictures by how full it is; while a seed is picked in the inventory, open like the bundle with that seed showing.
for (const name of ['seed_pouch', 'seed_pouch_some', 'seed_pouch_full']) {
	writeJson(`models/item/${name}.json`, {parent: 'minecraft:item/generated', textures: {layer0: `${NS}:item/${name}`}});
}
writeJson('models/item/seed_pouch_open_back.json', {parent: 'minecraft:item/template_bundle_open_back', textures: {layer0: `${NS}:item/seed_pouch_open_back`}});
writeJson('models/item/seed_pouch_open_front.json', {parent: 'minecraft:item/template_bundle_open_front', textures: {layer0: `${NS}:item/seed_pouch_open_front`}});
const pouchByFullness = {
	type: 'minecraft:range_dispatch',
	property: 'minecraft:bundle/fullness',
	entries: [
		{threshold: 0.01, model: {type: 'minecraft:model', model: `${NS}:item/seed_pouch_some`}},
		{threshold: 0.75, model: {type: 'minecraft:model', model: `${NS}:item/seed_pouch_full`}},
	],
	fallback: {type: 'minecraft:model', model: `${NS}:item/seed_pouch`},
};
writeJson('items/seed_pouch.json', {model: {
	type: 'minecraft:select',
	property: 'minecraft:display_context',
	cases: [{when: 'gui', model: {
		type: 'minecraft:condition',
		property: 'minecraft:bundle/has_selected_item',
		on_true: {type: 'minecraft:composite', models: [
			{type: 'minecraft:model', model: `${NS}:item/seed_pouch_open_back`},
			{type: 'minecraft:bundle/selected_item'},
			{type: 'minecraft:model', model: `${NS}:item/seed_pouch_open_front`},
		]},
		on_false: pouchByFullness,
	}}],
	fallback: pouchByFullness,
}});
itemModel('mulch', [`${NS}:item/mulch`], false);
itemModel('goal_tag', [`${NS}:item/goal_tag`], false);
itemModel('almanac', [`${NS}:item/almanac`], false);
itemModel('magnifier', [`${NS}:item/magnifier`], false);

// ---- crops (design 5.8): wheat, carrot, potato, beetroot, pumpkin and melon. Four planes in a # like minecraft:block/crop.
// Leaves and stalks are not tinted; the fruit (ears, roots, tubers, gourds) is drawn in the seven grays on its own layer (tintindex 0).
// Sprout and withered are shared by every crop. Stages: sprout, bud (growing), bloom (in flower), seed (ripe), withered.

const CROP = {...GREEN, w: 'f6f6ea', y: 'f2d23a', Y: 'd6aa1e', s: 'cdb870', S: 'a88f4c', r: 'a8344a', R: '7e2236',
	b: '8a6a3a', B: '6b5030', t: '9a8a5a'};
const CROPS = ['wheat', 'carrot', 'potato', 'beetroot', 'pumpkin', 'melon'];

function blank() {
	return Array.from({length: 16}, () => Array(16).fill(CLEAR));
}

/** Puts a pixel: c is a palette letter of CROP or GRAY (the fruit layer). Outside the picture is ignored. */
function dot(px, x, y, c) {
	if (x < 0 || x > 15 || y < 0 || y > 15) return;
	const col = CROP[c] || GRAY[c];
	if (!col) throw new Error(`no colour for '${c}'`);
	px[y][x] = hex(col);
}

/** A straight line of one letter, or of letters taken in turn from a string. */
function line(px, x0, y0, x1, y1, c) {
	const n = Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0));
	for (let i = 0; i <= n; i++) {
		const x = Math.round(x0 + (x1 - x0) * (n === 0 ? 0 : i / n));
		const y = Math.round(y0 + (y1 - y0) * (n === 0 ? 0 : i / n));
		dot(px, x, y, c.length > 1 ? c[i % c.length] : c);
	}
}

/** A filled ellipse with a light from the upper left, in the given letters from dark to light. */
function blob(px, cx, cy, rx, ry, shades) {
	for (let y = Math.floor(cy - ry); y <= Math.ceil(cy + ry); y++) {
		for (let x = Math.floor(cx - rx); x <= Math.ceil(cx + rx); x++) {
			const d = ((x - cx) / (rx + 0.5)) ** 2 + ((y - cy) / (ry + 0.5)) ** 2;
			if (d > 1) continue;
			const light = 1 - d * 0.6 - ((x - cx) / (rx + 1) + (y - cy) / (ry + 1)) * 0.35;
			const i = Math.max(0, Math.min(shades.length - 1, Math.round(light * (shades.length - 1))));
			dot(px, x, y, shades[i]);
		}
	}
}

const GRAY_SHADES = 'EDNMLVW';

// Shared sprout: little pairs of leaves along the row.
const cropSprout = blank();
for (const x of [2, 7, 12]) {
	line(cropSprout, x, 15, x, 12, 'g');
	dot(cropSprout, x - 1, 12, 'l'); dot(cropSprout, x - 2, 11, 'h');
	dot(cropSprout, x + 1, 12, 'L'); dot(cropSprout, x + 2, 11, 'l');
}
writeTexture('block', 'crop_sprout', cropSprout);

// Shared withered: bent brown stalks.
const cropWithered = blank();
for (const x of [2, 7, 12]) {
	line(cropWithered, x, 15, x, 9, 'tbB');
	line(cropWithered, x, 9, x + 2, 11, 'b');
	line(cropWithered, x, 12, x - 2, 13, 'B');
}
writeTexture('block', 'crop_withered', cropWithered);

/** Wheat: stalks of two heights; the ears are green in bloom (with white anthers) and grey (tinted) when ripe. */
function wheatPictures() {
	const stalks = (px, top, colors) => {
		[2, 5, 8, 11, 14].forEach((x, i) => {
			const t = top + (i % 2) * 2;
			line(px, x, 15, x, t, colors);
			dot(px, x + (i % 2 ? -1 : 1), t + 5, 'l');
		});
	};
	const ears = (px, top, shades, anthers) => {
		[2, 5, 8, 11, 14].forEach((x, i) => {
			const t = top + (i % 2) * 2 - 5;
			for (let y = t; y < t + 5; y++) {
				dot(px, x, y, shades[(y - t) % shades.length]);
				dot(px, x + ((y - t) % 2 ? 1 : -1), y, shades[(y - t + 1) % shades.length]);
				if (anthers && (y - t) % 2 === 0) dot(px, x + ((y - t) % 4 ? 2 : -2), y, 'w');
			}
		});
	};
	const growing = blank();
	stalks(growing, 7, 'gd');
	const bloom = blank();
	stalks(bloom, 6, 'gd');
	ears(bloom, 6, 'lLh', true);
	const ripeBase = blank();
	stalks(ripeBase, 6, 'sS');
	const ripeFruit = blank();
	ears(ripeFruit, 6, 'MLNV', false);
	return {growing, bloom, ripeBase, ripeFruit};
}

/** Carrot and beetroot: feathery (carrot) or broad (beetroot) leaves from three crowns; the root shows at the bottom when ripe. */
function rootPictures(broad) {
	const leaves = (px, top) => {
		for (const x of [3, 8, 13]) {
			if (broad) {
				blob(px, x - 1.5, top + 2.5, 1.2, 2.2, 'gLlh');
				blob(px, x + 1.5, top + 1.5, 1.2, 2.2, 'gLlh');
				line(px, x, 15, x - 1, top + 3, 'rR');
				line(px, x, 15, x + 1, top + 2, 'R');
			} else {
				line(px, x, 15, x - 2, top + 1, 'gL');
				line(px, x, 15, x, top, 'Lg');
				line(px, x, 15, x + 2, top + 1, 'gl');
				dot(px, x - 3, top + 2, 'l'); dot(px, x + 3, top + 2, 'L'); dot(px, x - 1, top + 3, 'h'); dot(px, x + 1, top + 4, 'h');
			}
		}
	};
	const growing = blank();
	leaves(growing, 9);
	const bloom = blank();
	leaves(bloom, 6);
	for (const x of [3, 8, 13]) {
		if (broad) {
			line(bloom, x, 6, x, 3, 'g');
			dot(bloom, x - 1, 4, 'h'); dot(bloom, x + 1, 3, 'h'); dot(bloom, x, 2, 'l');
		} else {
			line(bloom, x, 6, x, 4, 'g');
			for (const [dx, dy] of [[-1, 3], [0, 2], [1, 3], [-2, 4], [2, 4], [0, 3]]) dot(bloom, x + dx, dy, 'w');
		}
	}
	const ripeBase = blank();
	leaves(ripeBase, 5);
	const ripeFruit = blank();
	for (const x of [3, 8, 13]) {
		if (broad) blob(ripeFruit, x, 13.5, 2, 1.8, GRAY_SHADES);
		else {
			blob(ripeFruit, x, 13.5, 1.5, 1.2, GRAY_SHADES);
			dot(ripeFruit, x, 15, 'D');
		}
	}
	return {growing, bloom, ripeBase, ripeFruit};
}

/** Potato: round bushes; white flowers with yellow eyes in bloom; tubers peek out of the soil when ripe. */
function potatoPictures() {
	const bush = (px, top) => {
		for (const [x, dy] of [[3, 1], [8, 0], [13, 1]]) {
			line(px, x, 15, x, top + dy + 2, 'g');
			blob(px, x, top + dy + 2, 2.2, 2, 'kgLlh');
			blob(px, x - 1.5, top + dy + 5, 1.5, 1.2, 'gLl');
			blob(px, x + 1.5, top + dy + 5.5, 1.5, 1.2, 'gLl');
		}
	};
	const growing = blank();
	bush(growing, 8);
	const bloom = blank();
	bush(bloom, 5);
	for (const [x, y] of [[2, 4], [4, 5], [8, 3], [9, 5], [13, 4]]) {
		dot(bloom, x, y, 'y');
		dot(bloom, x - 1, y, 'w'); dot(bloom, x + 1, y, 'w'); dot(bloom, x, y - 1, 'w'); dot(bloom, x, y + 1, 'w');
	}
	const ripeBase = blank();
	bush(ripeBase, 5);
	const ripeFruit = blank();
	for (const x of [2.5, 8, 13.5]) blob(ripeFruit, x, 14, 1.8, 1.3, GRAY_SHADES);
	return {growing, bloom, ripeBase, ripeFruit};
}

/** Pumpkin and melon: a low vine with broad leaves; yellow flowers in bloom; a round gourd (ribbed or striped) when ripe. */
function gourdPictures(striped) {
	const vine = (px, top) => {
		line(px, 0, 14, 15, 13, 'gk');
		for (const [x, y] of [[2, top + 2], [7, top], [12, top + 1]]) {
			line(px, x, 14, x, y + 2, 'g');
			blob(px, x, y + 1, 2.4, 1.8, 'kgLlh');
		}
		dot(px, 15, 12, 'l'); dot(px, 14, 11, 'h'); dot(px, 0, 12, 'h');
	};
	const growing = blank();
	vine(growing, 10);
	const bloom = blank();
	vine(bloom, 8);
	for (const [x, y] of [[4, 7], [10, 6]]) {
		dot(bloom, x, y, 'Y');
		for (const [dx, dy] of [[-1, 0], [1, 0], [0, -1], [0, 1]]) dot(bloom, x + dx, y + dy, 'y');
	}
	const ripeBase = blank();
	vine(ripeBase, 9);
	const ripeFruit = blank();
	blob(ripeFruit, 7.5, 11, 4.5, 3.6, GRAY_SHADES);
	// Pumpkin ribs, melon stripes: darker columns over the gourd.
	for (let y = 7; y <= 15; y++) {
		for (let x = 3; x <= 12; x++) {
			if (ripeFruit[y][x][3] === 0) continue;
			const rib = striped ? (x + Math.floor(y / 3)) % 3 === 0 : x === 5 || x === 8 || x === 11;
			if (rib) dot(ripeFruit, x, y, striped ? 'D' : 'N');
		}
	}
	dot(ripeFruit, 7, 7, 'E'); dot(ripeFruit, 8, 6, 'E');
	return {growing, bloom, ripeBase, ripeFruit};
}

const CROP_PICTURES = {
	wheat: wheatPictures(),
	carrot: rootPictures(false),
	potato: potatoPictures(),
	beetroot: rootPictures(true),
	pumpkin: gourdPictures(false),
	melon: gourdPictures(true),
};

/** Four planes in a # (like minecraft:block/crop, sunk 1 pixel into farmland). An upper layer goes on both sides of the planes. */
function cropPlanes(texture, tint, offset) {
	const f = face(texture, tint);
	const elements = [];
	for (const o of offset === 0 ? [0] : [offset, -offset]) {
		for (const x of [4, 12]) {
			elements.push({from: [round3(x + o), -1, 0], to: [round3(x + o), 15, 16], shade_direction_override: 'up', faces: {west: f, east: f}});
		}
		for (const z of [4, 12]) {
			elements.push({from: [0, -1, round3(z + o)], to: [16, 15, round3(z + o)], shade_direction_override: 'up', faces: {north: f, south: f}});
		}
	}
	return elements;
}

/** A crop model: layers [texture key, texture, tint]. */
function cropModel(name, layers) {
	const textures = {particle: layers[0][1]};
	const elements = [];
	layers.forEach(([k, texture, tint], i) => {
		textures[k] = texture;
		elements.push(...cropPlanes('#' + k, tint, i * 0.02));
	});
	writeJson(`models/block/${name}.json`, {ambientocclusion: false, textures, elements});
}

cropModel('crop_sprout', [['crop', T('crop_sprout'), false]]);
cropModel('crop_withered', [['crop', T('crop_withered'), false]]);
for (const crop of CROPS) {
	const p = CROP_PICTURES[crop];
	writeTexture('block', `${crop}_growing`, p.growing);
	writeTexture('block', `${crop}_bloom`, p.bloom);
	writeTexture('block', `${crop}_ripe`, p.ripeBase);
	writeTexture('block', `${crop}_ripe_fruit`, p.ripeFruit);
	cropModel(`${crop}_growing`, [['crop', T(`${crop}_growing`), false]]);
	cropModel(`${crop}_bloom`, [['crop', T(`${crop}_bloom`), false]]);
	cropModel(`${crop}_ripe`, [['crop', T(`${crop}_ripe`), false], ['fruit', T(`${crop}_ripe_fruit`), true]]);
	// The model only depends on the stage ("size", "double", "picotee" and "glow" are left out of the keys).
	writeJson(`blockstates/${crop}.json`, {variants: {
		'stage=sprout': {model: `${NS}:block/crop_sprout`},
		'stage=bud': {model: `${NS}:block/${crop}_growing`},
		'stage=bloom': {model: `${NS}:block/${crop}_bloom`},
		'stage=seed': {model: `${NS}:block/${crop}_ripe`},
		'stage=withered': {model: `${NS}:block/crop_withered`},
	}});
}

// Crop seeds (items, not tinted): grains for wheat and beetroot, pale flat seeds for the gourds, little tubers for the potato.
writeTexture('item', 'wheat_seeds', art('wheat_seeds', SEED_ROWS, {b: 'a8903a', B: 'd6bc5a'}));
writeTexture('item', 'carrot_seeds', art('carrot_seeds', SEED_ROWS, {b: 'b0682a', B: 'e08a3a'}));
writeTexture('item', 'beetroot_seeds', art('beetroot_seeds', SEED_ROWS, {b: '6a2a2a', B: '9a4040'}));
writeTexture('item', 'pumpkin_seeds', art('pumpkin_seeds', SEED_ROWS, {b: 'c8b888', B: 'efe4c0'}));
writeTexture('item', 'melon_seeds', art('melon_seeds', SEED_ROWS, {b: '1e1a16', B: '4a4036'}));
const potatoSeeds = blank();
blob(potatoSeeds, 5.5, 8.5, 3, 2.2, 'BbtSs');
blob(potatoSeeds, 10.5, 10, 2.6, 2, 'BbtSs');
dot(potatoSeeds, 4, 8, 'B'); dot(potatoSeeds, 7, 9, 'B'); dot(potatoSeeds, 10, 10, 'B');
writeTexture('item', 'potato_seeds', potatoSeeds);
for (const crop of CROPS) itemModel(`${crop}_seeds`, [`${NS}:item/${crop}_seeds`], false);

// ---- bouquets, flower crowns and vases (design 5.10). Each flower head is its own layer (or element) tinted with that flower's colour
// (ak_garden:bouquet_color with its index for items, the vase's block tint with tintindex 0-4). Heads have one shape for every strain.

// A round head in the seven grays, 4x4, lit from the upper left.
const BOUQUET_HEAD = ['.LV.', 'LWVM', 'NMMD', '.ND.'];
const WRAP = {p: 'c9b78a', P: 'f2ead2', Q: 'e2d6b4', r: 'e07a9a', R: 'c45a7a'};
// Where each head sits (top-left corner) for 3, 4 and 5 flowers.
const BOUQUET_HEADS = {
	3: [[2, 3], [10, 3], [6, 1]],
	4: [[1, 4], [5, 1], [9, 1], [11, 5]],
	5: [[0, 5], [3, 1], [7, 0], [11, 2], [12, 6]],
};
const WRAP_ROWS = {
	8: '...pPPPPPPPPp...',
	9: '...pPQPPPPQPp...',
	10: '....rRrrrrRr....',
	11: '....pPQPPQPp....',
	12: '.....pPPPPp.....',
	13: '.....pPQQPp.....',
	14: '......pPPp......',
	15: '.......pp.......',
};
function blank16() {
	return Array.from({length: 16}, () => Array.from({length: 16}, () => CLEAR));
}
for (const [n, heads] of Object.entries(BOUQUET_HEADS)) {
	// The wrap with green stems running from each head down into the paper.
	const wrap = art(`bouquet_wrap_${n}`, WRAP_ROWS, WRAP);
	for (const [hx, hy] of heads) {
		const sx = hx + 1.5, sy = hy + 4;
		const steps = Math.max(1, 8 - sy);
		for (let k = 0; k <= steps; k++) {
			const y = Math.round(sy + k);
			const x = Math.round(sx + (7.5 - sx) * (k / (steps + 2)));
			if (y >= 0 && y < 8 && wrap[y][x][3] === 0) wrap[y][x] = hex(GREEN.g);
		}
	}
	writeTexture('item', `bouquet_wrap_${n}`, wrap);
	heads.forEach(([hx, hy], i) => {
		const pixels = blank16();
		BOUQUET_HEAD.forEach((row, dy) => [...row].forEach((ch, dx) => {
			if (ch !== '.') pixels[hy + dy][hx + dx] = hex(GRAY[ch]);
		}));
		writeTexture('item', `bouquet_head_${n}_${i}`, pixels);
	});
	const textures = {layer0: `${NS}:item/bouquet_wrap_${n}`};
	heads.forEach((_, i) => (textures['layer' + (i + 1)] = `${NS}:item/bouquet_head_${n}_${i}`));
	writeJson(`models/item/bouquet_${n}.json`, {parent: 'minecraft:item/generated', textures});
}
const bouquetModel = (n) => ({
	type: 'minecraft:model',
	model: `${NS}:item/bouquet_${n}`,
	tints: [{type: 'minecraft:constant', value: -1}, ...BOUQUET_HEADS[n].map((_, i) => ({type: `${NS}:bouquet_color`, index: i}))],
});
writeJson('items/bouquet.json', {model: {
	type: 'minecraft:select',
	property: `${NS}:bouquet_size`,
	cases: [{when: '4', model: bouquetModel(4)}, {when: '5', model: bouquetModel(5)}],
	fallback: bouquetModel(3),
}});

// Block-atlas textures shared by the crown and the vase: a gray head and green leaves.
writeTexture('block', 'bouquet_head', noise('bouquet_head', 71, (x, y, r) => {
	const lit = (15 - x + 15 - y) / 30;
	const g = lit + (r - 0.5) * 0.25;
	return g > 0.75 ? GRAY.W : g > 0.6 ? GRAY.V : g > 0.45 ? GRAY.L : g > 0.3 ? GRAY.M : GRAY.N;
}));
writeTexture('block', 'crown_leaf', noise('crown_leaf', 73, (x, y, r) => (r < 0.3 ? GREEN.d : r < 0.7 ? GREEN.g : GREEN.L)));

// Flower crown: a flat ring of leaves with four heads, worn on the head (the item model is drawn on the head, design 5.10).
function tinted(from, to, tint) {
	const faces = {};
	for (const d of ['down', 'up', 'north', 'south', 'west', 'east']) faces[d] = {texture: '#head', tintindex: tint};
	return {from, to, faces};
}
const CROWN_RING = [
	cuboid([1.5, 0, 1.5], [14.5, 1.5, 3], {all: '#leaf'}),
	cuboid([1.5, 0, 13], [14.5, 1.5, 14.5], {all: '#leaf'}),
	cuboid([1.5, 0, 3], [3, 1.5, 13], {all: '#leaf'}),
	cuboid([13, 0, 3], [14.5, 1.5, 13], {all: '#leaf'}),
	cuboid([1, 0.5, 1], [3, 2.5, 3], {all: '#leaf'}),
	cuboid([13, 0.5, 1], [15, 2.5, 3], {all: '#leaf'}),
	cuboid([1, 0.5, 13], [3, 2.5, 15], {all: '#leaf'}),
	cuboid([13, 0.5, 13], [15, 2.5, 15], {all: '#leaf'}),
];
const CROWN_HEADS = [
	tinted([6.5, 1, 0.75], [9.5, 4, 3.75], 0),
	tinted([12.25, 1, 6.5], [15.25, 4, 9.5], 1),
	tinted([6.5, 1, 12.25], [9.5, 4, 15.25], 2),
	tinted([0.75, 1, 6.5], [3.75, 4, 9.5], 3),
];
writeJson('models/item/flower_crown.json', {
	textures: {leaf: T('crown_leaf'), head: T('bouquet_head'), particle: T('crown_leaf')},
	elements: [...CROWN_RING, ...CROWN_HEADS],
	display: {
		// On the head the model is drawn 0.625 blocks wide around the head's middle; the head's top is 14.4 model units up
		head: {rotation: [0, 0, 0], translation: [0, 14.2, 0], scale: [1, 1, 1]},
		gui: {rotation: [30, 225, 0], translation: [0, 3, 0], scale: [0.7, 0.7, 0.7]},
		ground: {rotation: [0, 0, 0], translation: [0, 3, 0], scale: [0.4, 0.4, 0.4]},
		fixed: {rotation: [90, 0, 0], translation: [0, 0, -3], scale: [0.6, 0.6, 0.6]},
		thirdperson_righthand: {rotation: [75, 45, 0], translation: [0, 2.5, 0], scale: [0.4, 0.4, 0.4]},
		thirdperson_lefthand: {rotation: [75, 45, 0], translation: [0, 2.5, 0], scale: [0.4, 0.4, 0.4]},
		firstperson_righthand: {rotation: [0, 45, 0], translation: [0, 2, 0], scale: [0.45, 0.45, 0.45]},
		firstperson_lefthand: {rotation: [0, 225, 0], translation: [0, 2, 0], scale: [0.45, 0.45, 0.45]},
	},
});
writeJson('items/flower_crown.json', {model: {
	type: 'minecraft:model',
	model: `${NS}:item/flower_crown`,
	tints: [0, 1, 2, 3].map((i) => ({type: `${NS}:bouquet_color`, index: i})),
}});

// Flower vase: a cream jar with a blue band, and up to five heads on stems (multipart by "flowers").
writeTexture('block', 'flower_vase', noise('flower_vase', 79, (x, y, r) => {
	if (y >= 6 && y <= 8) return y === 7 ? '3f5f96' : '5a7fb8';
	if (y === 0) return 'f2ead8';
	return r < 0.15 ? 'd8ccb2' : 'e8dcc4';
}));
writeJson('models/block/flower_vase.json', {
	parent: 'minecraft:block/block',
	textures: {side: T('flower_vase'), top: 'minecraft:block/white_terracotta', inside: 'minecraft:block/brown_terracotta', particle: T('flower_vase')},
	elements: [
		{from: [5, 0, 5], to: [11, 7, 11], faces: {
			down: {texture: '#top'}, up: {texture: '#top'},
			north: {uv: [5, 4, 11, 11], texture: '#side'}, south: {uv: [5, 4, 11, 11], texture: '#side'},
			west: {uv: [5, 4, 11, 11], texture: '#side'}, east: {uv: [5, 4, 11, 11], texture: '#side'}}},
		{from: [6, 7, 6], to: [10, 9, 10], faces: {
			up: {texture: '#inside'},
			north: {uv: [6, 2, 10, 4], texture: '#side'}, south: {uv: [6, 2, 10, 4], texture: '#side'},
			west: {uv: [6, 2, 10, 4], texture: '#side'}, east: {uv: [6, 2, 10, 4], texture: '#side'}}},
		{from: [5.5, 9, 5.5], to: [10.5, 10, 10.5], faces: {
			down: {texture: '#top'}, up: {texture: '#inside'},
			north: {uv: [5, 0, 10, 1], texture: '#side'}, south: {uv: [5, 0, 10, 1], texture: '#side'},
			west: {uv: [5, 0, 10, 1], texture: '#side'}, east: {uv: [5, 0, 10, 1], texture: '#side'}}},
	],
});
// Each head: [x, z, height of the head's bottom]. The stem runs straight up from inside the neck.
const VASE_HEADS = [[8, 8, 14.5], [6.2, 7, 13], [9.8, 8.6, 13.5], [7.4, 10, 12], [9.6, 6.2, 12]];
VASE_HEADS.forEach(([x, z, y], i) => {
	writeJson(`models/block/flower_vase_head_${i}.json`, {
		textures: {head: T('bouquet_head'), stem: T('crown_leaf'), particle: T('bouquet_head')},
		elements: [
			cuboid([x - 0.4, 9, z - 0.4], [x + 0.4, y, z + 0.4], {all: '#stem'}),
			tinted([x - 1.5, y, z - 1.5], [x + 1.5, y + 2.5, z + 1.5], i),
		],
	});
});
writeJson('blockstates/flower_vase.json', {multipart: [
	{apply: {model: `${NS}:block/flower_vase`}},
	...VASE_HEADS.map((_, i) => ({
		when: {flowers: Array.from({length: 5 - i}, (_, k) => String(i + 1 + k)).join('|')},
		apply: {model: `${NS}:block/flower_vase_head_${i}`},
	})),
]});
writeJson('items/flower_vase.json', {model: {type: 'minecraft:model', model: `${NS}:block/flower_vase`}});

console.log('assets written to ' + ASSETS);
