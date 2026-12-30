// AK Garden Breeding: makes the AK Trade Expansion integration data (design 11.1).
//   node tools/data/trade.js
// Reads the named varieties (data/ak_garden/ak_garden/variety) and writes, into data/ak_garden/ak_trade_expansion/:
//   goods/cut_<variety>.json         a cut flower of each named variety, with a fixed look (the pattern's "*" filled in)
//   goods/cut_wild_<strain>_<n>.json a cut flower of each strain sample (the wild look)
//   goods/seeds_<strain>_<n>.json    pure seeds of each strain sample (buy only)
//   goods/any_{cut_flower,plant,seeds}.json  any cut flower / plant / seed, at every market, priced by Garden (11.3)
//   market_profile_addition/<village>.json  the flowers each kind of village likes
//   facility/florist.json            the florist building of the village development (design 11.5; Trade Expansion 0.3.29, its N-12).
//                                    Its structure is made by tools/structures/genflorist.js
// Every file only loads when AK Trade Expansion is installed. Run again after changing the varieties or the samples.
'use strict';
const fs = require('fs');
const path = require('path');

const ROOT = path.resolve(__dirname, '..', '..');
const DATA = path.join(ROOT, 'src', 'main', 'resources', 'data', 'ak_garden');
const VARIETIES = path.join(DATA, 'ak_garden', 'variety');
const OUT = path.join(DATA, 'ak_trade_expansion');
const NS = 'ak_garden';
const LOAD = [{condition: 'fabric:all_mods_loaded', values: ['ak_trade_expansion']}];

/** Must match ModStrains (Strain.samples) of the flower strains. The crops (design 5.8) have no goods of their own: their seeds sell as "any_seeds". */
const SAMPLES = {
	tulip: ['RybD-SLlPn-000001', 'RYbD-SLlPn-000001', 'rybD-SLlPn-000001', 'Rybd-SLlPn-000001'],
	daisy: ['rybD-SLlPn-000001', 'rYbD-SLlPn-000001', 'ryBD-SLlPn-000001', 'rybd-SllPn-000001'],
	bell: ['rybD-SllPn-000001', 'RyBD-SLLPn-000001', 'ryBD-SLlPn-000001'],
	rose: ['RybD-SLlPn-000001', 'RybD-sLLPn-000001', 'Rybd-sLLPn-000001'],
	torchflower: ['RYbD-SLlPn-000001'],
	pitcher: ['ryBD-SLLPn-000001'],
	eyeblossom: ['rybD-SLlPn-000001', 'rybd-SllPn-000001'],
	cactus: ['Rybd-SLlPn-000001'],
};
/** Must match ColorMap.DEFAULT: pigment bits (red 1, yellow 2, blue 4) of each colour name. */
const PIGMENTS = {white: 0, red: 1, yellow: 2, blue: 4, orange: 3, purple: 5, green: 6, brown: 7};
const FILL = ['', 'white', 'normal', 'single', 'medium', 'plain', 'none'];

const VILLAGES = {
	plains_village: ['yellow', 'pink'],
	desert_village: ['red', 'orange'],
	snowy_village: ['white', 'blue'],
	taiga_village: ['purple', 'brown'],
	savanna_village: ['orange', 'yellow'],
	swamp: ['green', 'blue'],
	jungle: ['green', 'blue'],
};
const LIKED_MULTIPLIER = 1.3;
/** How often a cut flower runs short at a market, against other goods: 16 of one certain variety are hard to bring in 3 days (Trade Expansion 2.0.0). */
const SHORTAGE_WEIGHT = 0.25;

/** Same as core/show/Rarity.of (design 7.3), from the parts of a variety key. */
function rarity([, color, depth, form, size, pattern, special]) {
	const bits = PIGMENTS[color] ?? 0;
	let score = 0;
	if (bits & 4) score += 8;
	const count = [1, 2, 4].filter((b) => bits & b).length;
	score += count === 0 ? 2 : count === 2 ? 4 : count === 3 ? 6 : 0;
	if (form === 'double') score += 5;
	if (pattern === 'picotee') score += 5;
	if (depth === 'pale') score += 2;
	if (size === 'small') score += 2;
	if (special === 'rainbow' || special === 'rainbow_glow') score += 15;
	if (special === 'glow' || special === 'rainbow_glow') score += 15;
	return Math.min(30, score);
}

/** The look of a pure sample genome ("RybD-SLlPn-000001": one haplotype, both the same). */
function sampleKey(strain, genes) {
	const [c, s] = genes.split('-');
	const bits = (c[0] === 'R' ? 1 : 0) | (c[1] === 'Y' ? 2 : 0) | (c[2] === 'B' ? 4 : 0);
	const color = Object.keys(PIGMENTS).find((k) => PIGMENTS[k] === bits);
	const depth = c[3] === 'D' ? 'deep' : 'pale';
	const form = s[0] === 'S' ? 'single' : 'double';
	const large = (s[1] === 'L' ? 2 : 0) + (s[2] === 'L' ? 2 : 0);
	const size = large <= 1 ? 'small' : large === 2 ? 'medium' : 'large';
	const pattern = s[3] === 'P' ? 'plain' : 'picotee';
	return [strain, color, depth, form, size, pattern, 'none'];
}

/** "pink" is a pale red in the village table. */
function liked(parts, colors) {
	return colors.some((c) => (c === 'pink' ? parts[1] === 'red' && parts[2] === 'pale' : parts[1] === c));
}

function writeJson(rel, data) {
	const file = path.join(OUT, rel);
	fs.mkdirSync(path.dirname(file), {recursive: true});
	fs.writeFileSync(file, JSON.stringify({'fabric:load_conditions': LOAD, ...data}, null, 2) + '\n');
}

fs.rmSync(OUT, {recursive: true, force: true});

const named = [];
const taken = new Set();
for (const file of fs.readdirSync(VARIETIES).filter((f) => f.endsWith('.json')).sort()) {
	const def = JSON.parse(fs.readFileSync(path.join(VARIETIES, file), 'utf8'));
	const parts = def.key.split('/').map((p, i) => (p === '*' ? FILL[i] : p));
	const id = file.replace(/\.json$/, '');
	if (taken.has(parts.join('/'))) throw new Error(`${id}: another named variety already sells ${parts.join('/')}`);
	taken.add(parts.join('/'));
	writeJson(`goods/cut_${id}.json`, {
		item: `${NS}:cut_flower`,
		components: {[`${NS}:variety`]: parts.join('/')},
		base_price: 10 + rarity(parts) * 3,
		elasticity: 32,
		target_stock: 8,
		shortage_weight: SHORTAGE_WEIGHT,
	});
	named.push({goods: `${NS}:cut_${id}`, parts});
}

const wild = [];
const seeds = [];
let lineage = 1;
for (const [strain, samples] of Object.entries(SAMPLES)) {
	samples.forEach((genes, i) => {
		const parts = sampleKey(strain, genes);
		// A wild look that is also a named variety's fixed look is sold as the named variety (one goods per look).
		if (!taken.has(parts.join('/'))) {
			taken.add(parts.join('/'));
			writeJson(`goods/cut_wild_${strain}_${i + 1}.json`, {
				item: `${NS}:cut_flower`,
				components: {[`${NS}:variety`]: parts.join('/')},
				base_price: 6,
				elasticity: 64,
				target_stock: 32,
				shortage_weight: SHORTAGE_WEIGHT,
			});
			wild.push(`${NS}:cut_wild_${strain}_${i + 1}`);
		}
		writeJson(`goods/seeds_${strain}_${i + 1}.json`, {
			item: `${NS}:${strain}_seeds`,
			components: {[`${NS}:genome`]: {chromosomes: genes, lineage: [{id: 9000 + lineage++, biome: `${NS}:market`, share: 1.0}]}},
			base_price: 25,
			sell: false,
			target_stock: 8,
		});
		seeds.push(`${NS}:seeds_${strain}_${i + 1}`);
	});
}

// Goods that take any cut flower / plant / seed at every market (design 11.3). Garden prices each item through
// Trade Expansion's ItemValuation (compat/trade/TradeIntegration); the item_name and lore here name the row and match no real item.
const ANY = [
	{id: 'any_cut_flower', item: `${NS}:cut_flower`, base_price: 6},
	{id: 'any_plant', item: `${NS}:tulip_plant`, base_price: 12},
	{id: 'any_seeds', item: `${NS}:tulip_seeds`, base_price: 3},
	// Bouquets and flower crowns (design 5.10・11.3): the ratio adds up their flowers, so the base price is a cut flower's
	{id: 'any_bouquet', item: `${NS}:bouquet`, base_price: 6},
];
for (const any of ANY) {
	writeJson(`goods/${any.id}.json`, {
		item: any.item,
		components: {
			'minecraft:item_name': {translate: `goods.${NS}.${any.id}`},
			'minecraft:lore': [{translate: `goods.${NS}.any.lore`, color: 'gray', italic: false}],
		},
		base_price: any.base_price,
		elasticity: 64,
		target_stock: 16,
		buy: false,
		sell: true,
		auto_add: [],
	});
}

for (const [village, colors] of Object.entries(VILLAGES)) {
	const likedGoods = named.filter((n) => liked(n.parts, colors)).map((n) => n.goods);
	writeJson(`market_profile_addition/${village}.json`, {
		profiles: [`ak_trade_expansion:${village}`],
		pools: [
			{rolls: 2, entries: likedGoods.map((g) => ({goods: g, weight: 3}))},
			{rolls: 1, entries: wild.map((g) => ({goods: g, weight: 2}))},
			{rolls: 1, entries: seeds.map((g) => ({goods: g, weight: 1}))},
		],
		price_modifiers: likedGoods.map((g) => ({goods: g, multiplier: LIKED_MULTIPLIER})),
	});
}

// The florist (design 11.5): Garden's goods sell for more, the market deals in more flowers and asks for more plants.
const FLORIST_PRICE = 1.25;
const anyGoods = ['any_cut_flower', 'any_plant', 'any_seeds', 'any_bouquet'].map((id) => `${NS}:${id}`);
writeJson('facility/florist.json', {
	kind: `${NS}:florist`,
	order: 30,
	icon: `${NS}:tulip_plant`,
	cost: 2500,
	structure: `${NS}:florist`,
	wanted: [
		{tag: 'minecraft:small_flowers', count: 16, value: 2},
		{item: 'minecraft:flower_pot', count: 8, value: 3},
		{tag: 'minecraft:planks', count: 32, value: 1},
	],
	effects: 2,
	perk: 'none',
	tab: 'quest',
	bonus: {
		price_modifiers: [...anyGoods, ...named.map((n) => n.goods), ...wild, ...seeds].map((g) => ({goods: g, multiplier: FLORIST_PRICE})),
		goods: [...named.map((n) => n.goods), ...seeds],
		extra_goods: 3,
		requests: [{kind: `${NS}:flower`, chance_multiplier: 2.0, extra_slots: 1}],
	},
});

console.log(`trade data written to ${OUT}: ${named.length} named, ${wild.length} wild, ${seeds.length} seeds`);
