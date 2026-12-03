// AK Garden Breeding: checks that no wild flower looks like a named variety (design 4.4.3).
//   node tools/data/wildcheck.js
// For every wild flower (data/ak_garden/ak_garden/wild), tries every look it can have when dug: the second set may turn
// any strong gene but the depth into the weak one (hidden_recessive), its two size genes are picked at random, and the
// bloom size may move one step up or down. The unit test BundledDataTest makes the same check on every build. If one of those
// looks fits a named variety's key (data/ak_garden/ak_garden/variety), the wild flower's cut flower would carry that name,
// so the key must change. Uses the default color map (ColorMap.DEFAULT). Exits with 1 when something overlaps.
'use strict';
const fs = require('fs');
const path = require('path');

const ROOT = path.resolve(__dirname, '..', '..');
const DATA = path.join(ROOT, 'src', 'main', 'resources', 'data', 'ak_garden', 'ak_garden');
const COLORS = {'': 'white', R: 'red', Y: 'yellow', B: 'blue', RY: 'orange', RB: 'purple', YB: 'green', RYB: 'brown'};
const SIZES = ['small', 'medium', 'large'];

function readAll(dir) {
	return fs.readdirSync(dir).filter(f => f.endsWith('.json'))
		.map(f => [f.replace(/\.json$/, ''), JSON.parse(fs.readFileSync(path.join(dir, f), 'utf8'))]);
}

const isStrong = g => g === g.toUpperCase();

/** Every look (variety key) a dug wild flower can bloom with. */
function wildLooks(wild) {
	const [color, shape] = wild.genes.split('-');
	// R Y B D | S L L P (the special gene is always n for wild flowers)
	const first = [...color.slice(0, 4), ...shape.slice(0, 4)];
	// The second set may weaken any strong gene except the depth (3); its two size genes (5, 6) are picked at random
	// (WildGenes), so they may be L even when the first set has l.
	const free = first.map((g, i) => i === 5 || i === 6 || (i !== 3 && isStrong(g)) ? i : -1).filter(i => i >= 0);
	const looks = new Set();
	for (let mask = 0; mask < (1 << free.length); mask++) {
		const second = [...first];
		free.forEach((i, k) => {
			if (i === 5 || i === 6) second[i] = mask >> k & 1 ? 'L' : 'l';
			else if (mask >> k & 1) second[i] = second[i].toLowerCase();
		});
		const has = i => isStrong(first[i]) || isStrong(second[i]);
		const pigments = (has(0) ? 'R' : '') + (has(1) ? 'Y' : '') + (has(2) ? 'B' : '');
		const depth = ['pale', 'normal', 'deep'][(first[3] === 'D') + (second[3] === 'D')];
		const form = has(4) ? 'single' : 'double';
		const large = [5, 6].reduce((n, i) => n + (first[i] === 'L') + (second[i] === 'L'), 0);
		const size = large <= 1 ? 0 : large === 2 ? 1 : 2;
		const pattern = has(7) ? 'plain' : 'picotee';
		for (const step of [-1, 0, 1]) {
			const s = SIZES[Math.max(0, Math.min(2, size + step))];
			looks.add([wild.strain, COLORS[pigments], depth, form, s, pattern, 'none'].join('/'));
		}
	}
	return looks;
}

const varieties = readAll(path.join(DATA, 'variety'));
let overlaps = 0;
for (const [id, wild] of readAll(path.join(DATA, 'wild'))) {
	for (const look of wildLooks(wild)) {
		const parts = look.split('/');
		for (const [vid, v] of varieties) {
			if (v.key.split('/').every((p, i) => p === '*' || p === parts[i])) {
				console.log(`wild ${id} can look like ${vid}: ${look}`);
				overlaps++;
			}
		}
	}
}
console.log(overlaps === 0 ? 'no wild flower looks like a named variety' : `${overlaps} overlaps`);
process.exit(overlaps === 0 ? 0 : 1);
