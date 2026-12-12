// AK Garden Breeding: recipe unlocks (design 5.3). Writes one advancement per recipe under
// src/main/resources/data/ak_garden/advancement/recipes/<category>/<recipe>.json, like vanilla's: the recipe is
// given to the recipe book as soon as the player holds one of the listed items.
//   node tools/data/recipes.js
// The sport fertilizer is not here: it is an almanac reward (design 6.5). The cut flower → dye recipe is special.

const fs = require('fs');
const path = require('path');

const ROOT = path.resolve(__dirname, '..', '..');
const DATA = path.join(ROOT, 'src', 'main', 'resources', 'data', 'ak_garden');
const NS = 'ak_garden';

const STRAINS = ['tulip', 'daisy', 'bell', 'rose', 'torchflower', 'pitcher', 'eyeblossom', 'cactus'];
const PLANTS = STRAINS.map((s) => `${NS}:${s}_plant`);
const SEEDS = STRAINS.map((s) => `${NS}:${s}_seeds`);

// recipe: [book category (folder), {criterion: items}]. Any one criterion unlocks.
const UNLOCKS = {
	// Getting started: the trowel with the first iron or the first flower; the almanac with the first plant (design 5.3).
	trowel: ['tools', {has_iron_ingot: ['minecraft:iron_ingot'], has_flower: ['#minecraft:flowers']}],
	almanac: ['misc', {has_plant: PLANTS}],
	magnifier: ['tools', {has_plant: PLANTS}],
	pollinator_brush: ['tools', {has_plant: PLANTS}],
	graft_shears: ['tools', {has_plant: PLANTS}],
	mulch: ['misc', {has_leaf_litter: ['minecraft:leaf_litter'], has_plant: PLANTS}],
	flowerbed_soil: ['building_blocks', {has_plant: PLANTS, has_mulch: [`${NS}:mulch`]}],
	moist_flowerbed_soil: ['building_blocks', {has_flowerbed_soil: [`${NS}:flowerbed_soil`]}],
	sandy_flowerbed_soil: ['building_blocks', {has_flowerbed_soil: [`${NS}:flowerbed_soil`]}],
	seed_pouch: ['tools', {has_seeds: SEEDS}],
	goal_tag: ['misc', {has_seeds: SEEDS}],
	seed_shelf: ['decorations', {has_seeds: SEEDS}],
	breeding_bed: ['decorations', {has_seeds: SEEDS}],
	display_stand: ['decorations', {has_plant: PLANTS, has_cut_flower: [`${NS}:cut_flower`]}],
	show_sign: ['decorations', {has_plant: PLANTS, has_cut_flower: [`${NS}:cut_flower`]}],
	flower_vase: ['decorations', {has_cut_flower: [`${NS}:cut_flower`]}],
	// The no-cross tag (design 5.6) once natural crossing can happen: with the first plant.
	no_cross_tag: ['decorations', {has_plant: PLANTS}],
};

const out = path.join(DATA, 'advancement', 'recipes');
fs.rmSync(out, {recursive: true, force: true});
for (const [recipe, [category, triggers]] of Object.entries(UNLOCKS)) {
	if (!fs.existsSync(path.join(DATA, 'recipe', recipe + '.json'))) throw new Error('no recipe ' + recipe);
	const id = `${NS}:${recipe}`;
	const criteria = {has_the_recipe: {conditions: {recipes: id}, trigger: 'minecraft:recipe_unlocked'}};
	for (const [name, items] of Object.entries(triggers)) {
		const holder = items.length === 1 ? items[0] : items;
		criteria[name] = {conditions: {items: [{items: holder}]}, trigger: 'minecraft:inventory_changed'};
	}
	const advancement = {
		parent: 'minecraft:recipes/root',
		criteria,
		requirements: [Object.keys(criteria)],
		rewards: {recipes: [id]},
	};
	const file = path.join(out, category, recipe + '.json');
	fs.mkdirSync(path.dirname(file), {recursive: true});
	fs.writeFileSync(file, JSON.stringify(advancement, null, 2) + '\n');
}
console.log(`${Object.keys(UNLOCKS).length} recipe unlocks written to ${out}`);
