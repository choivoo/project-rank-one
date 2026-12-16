'use strict';
// Runs Pokémon Showdown battles ([Gen 9 Champions] BSS Reg M-D, singles, bring 6 pick 3)
// between bots. "rankone" players ask the app engine (RankOneBot.java) for every decision and
// see only their own request plus the public log. "random" is Showdown's RandomPlayerAI.
// Usage: node driver.js <games> <p1kind> <p2kind> <outdir> [seed]
const {spawn} = require('child_process');
const fs = require('fs');
const path = require('path');
const readline = require('readline');
const {BattleStream, getPlayerStreams, Teams, TeamValidator, Dex, PRNG} = require('pokemon-showdown');
const {RandomPlayerAI} = require('pokemon-showdown/dist/sim/tools/random-player-ai');

const FORMAT = 'gen9championsbssregmd';
const ROOT = process.env.RANKONE_ROOT || path.resolve(__dirname, '..', '..');
const dex = Dex.forFormat(FORMAT);
const validator = new TeamValidator(FORMAT);
const COMMON_ITEMS = ['Leftovers', 'Sitrus Berry', 'Focus Sash', 'Life Orb', 'Choice Scarf', 'Choice Band', 'Choice Specs',
	'Assault Vest', 'Lum Berry', 'Rocky Helmet', 'Shell Bell', 'Quick Claw', 'Mental Herb', 'White Herb', 'Bright Powder',
	'Scope Lens', 'Kings Rock', 'Black Glasses', 'Charcoal', 'Mystic Water', 'Miracle Seed', 'Magnet', 'Never-Melt Ice'];

function makeTeam(seed) {
	for (let attempt = 0; attempt < 400; attempt++) {
		const team = Teams.getGenerator('gen9championsrandombattle', [seed[0], seed[1], seed[2], attempt]).getTeam();
		const used = new Set();
		for (const set of team) {
			set.level = 50;
			if (used.has(set.item) || !set.item) {
				set.item = COMMON_ITEMS.find(i => !used.has(i) && dex.items.get(i).exists) || '';
			}
			used.add(set.item);
		}
		const problems = validator.validateTeam(team);
		if (!problems) return team;
	}
	throw new Error('could not build a legal team');
}

class RankOnePlayer {
	constructor(stream, side, label, budget) {
		this.stream = stream; this.side = side; this.label = label; this.opp = side === 'p1' ? 'p2' : 'p1';
		this.proc = spawn('java', ['-cp', path.join(ROOT, 'build/core'), path.join(__dirname, 'RankOneBot.java'), ROOT, String(budget)],
			{stdio: ['pipe', 'pipe', 'inherit']});
		this.lines = readline.createInterface({input: this.proc.stdout});
		this.pending = [];
		this.lines.on('line', l => { const r = this.pending.shift(); if (r) r(l); });
		this.oppTeam = []; this.oppMons = new Map(); this.oppActive = null; this.boosts = {p1: {}, p2: {}};
		this.field = {weather: 'NONE', terrain: 'NONE', trickroom: 0, gravity: 0};
		this.sides = {p1: emptySide(), p2: emptySide()}; this.megaUsed = {p1: false, p2: false}; this.decisions = 0;
	}
	ask(text) { return new Promise(res => { this.pending.push(res); this.proc.stdin.write(text + 'END\n'); }); }
	async start() {
		for await (const chunk of this.stream) {
			for (const line of chunk.split('\n')) await this.receive(line);
		}
		this.proc.stdin.end();
	}
	async receive(line) {
		if (!line.startsWith('|')) return;
		const p = line.split('|');
		const cmd = p[1];
		if (cmd === 'request') { if (p[2]) await this.request(JSON.parse(p[2])); return; }
		if (cmd === 'poke' && p[2] === this.opp) this.oppTeam.push(p[3].split(',')[0]);
		if (cmd === 'switch' || cmd === 'drag' || cmd === 'detailschange' || cmd === 'replace') {
			const who = p[2].slice(0, 2); const species = p[3].split(',')[0];
			this.boosts[who] = cmd === 'detailschange' ? this.boosts[who] : {};
			if (who === this.opp) {
				const nick = p[2].slice(5);
				const mon = this.oppMons.get(nick) || {species, hp: 100, status: '', moves: new Set(), mega: false};
				if (cmd === 'detailschange') { mon.species = species; if (/-Mega/.test(species)) mon.mega = true; }
				else mon.species = mon.mega ? mon.species : species;
				if (p[4]) Object.assign(mon, parseHP(p[4]));
				this.oppMons.set(nick, mon); if (cmd !== 'detailschange') this.oppActive = nick;
			}
		}
		if (cmd === '-mega') this.megaUsed[p[2].slice(0, 2)] = true;
		if (['-damage', '-heal', '-sethp'].includes(cmd) && p[2].startsWith(this.opp)) {
			const mon = this.oppMons.get(p[2].slice(5)); if (mon) Object.assign(mon, parseHP(p[3]));
		}
		if (cmd === 'faint' && p[2].startsWith(this.opp)) { const mon = this.oppMons.get(p[2].slice(5)); if (mon) mon.hp = 0; }
		if (cmd === '-status' && p[2].startsWith(this.opp)) { const mon = this.oppMons.get(p[2].slice(5)); if (mon) mon.status = p[3]; }
		if (cmd === '-curestatus' && p[2].startsWith(this.opp)) { const mon = this.oppMons.get(p[2].slice(5)); if (mon) mon.status = ''; }
		if (cmd === 'move' && p[2].startsWith(this.opp)) { const mon = this.oppMons.get(p[2].slice(5)); if (mon) mon.moves.add(dex.moves.get(p[3]).id); }
		if (cmd === '-boost' || cmd === '-unboost') { const who = p[2].slice(0, 2); const n = (+p[4]) * (cmd === '-boost' ? 1 : -1); this.boosts[who][p[3]] = Math.max(-6, Math.min(6, (this.boosts[who][p[3]] || 0) + n)); }
		if (cmd === '-clearallboost') this.boosts = {p1: {}, p2: {}};
		if (cmd === '-clearboost' || cmd === '-clearnegativeboost') this.boosts[p[2].slice(0, 2)] = {};
		if (cmd === '-weather') this.field.weather = {RainDance: 'RAIN', SunnyDay: 'SUN', Sandstorm: 'SAND', Snowscape: 'SNOW', Snow: 'SNOW', none: 'NONE'}[p[2]] || 'NONE';
		if (cmd === '-fieldstart' || cmd === '-fieldend') {
			const on = cmd === '-fieldstart'; const what = p[2].replace('move: ', '');
			if (what.endsWith('Terrain')) this.field.terrain = on ? ({Electric:'ELECTRIC',Grassy:'GRASS',Psychic:'PSYCHIC',Misty:'MISTY'})[what.split(' ')[0]] || 'NONE' : 'NONE';
			if (what === 'Trick Room') this.field.trickroom = on ? 5 : 0;
			if (what === 'Gravity') this.field.gravity = on ? 5 : 0;
		}
		if (cmd === '-sidestart' || cmd === '-sideend') {
			const s = this.sides[p[2].slice(0, 2)]; const on = cmd === '-sidestart'; const what = p[3].replace('move: ', '');
			if (what === 'Stealth Rock') s.rocks = on ? 1 : 0;
			if (what === 'Spikes') s.spikes = on ? s.spikes + 1 : 0;
			if (what === 'Toxic Spikes') s.tspikes = on ? s.tspikes + 1 : 0;
			if (what === 'Sticky Web') s.web = on ? 1 : 0;
			if (what === 'Reflect') s.reflect = on ? 5 : 0;
			if (what === 'Light Screen') s.screen = on ? 5 : 0;
			if (what === 'Aurora Veil') { s.reflect = on ? 5 : 0; s.screen = on ? 5 : 0; }
			if (what === 'Tailwind') s.tailwind = on ? 4 : 0;
		}
	}
	async request(req) {
		if (req.wait) return;
		let choice;
		if (req.teamPreview) {
			const mine = req.side.pokemon.map(x => x.details.split(',')[0]);
			choice = await this.ask(`TYPE preview\nMYTEAM ${mine.join('|')}\nOPPTEAM ${this.oppTeam.join('|')}\nPICK ${req.maxChosenTeamSize || 3}\n`);
		} else {
			choice = await this.ask(this.encode(req));
		}
		this.decisions++;
		if (process.env.RANKONE_DEBUG) fs.appendFileSync(process.env.RANKONE_DEBUG, `${this.label}\n${req.teamPreview ? 'preview' : this.encode(req)}=> ${choice}\n\n`);
		if (choice === 'default' && !req.teamPreview && req.active) choice = firstLegal(req);
		this.stream.write(choice);
	}
	encode(req) {
		const out = ['TYPE move'];
		const f = this.field;
		out.push(`FIELD ${f.weather} ${f.trickroom} ${f.terrain} ${f.gravity}`);
		for (const [i, sd] of [[0, this.side], [1, this.opp]]) {
			const s = this.sides[sd];
			out.push(`SIDE ${i} ${s.rocks} ${s.spikes} ${s.tspikes} ${s.web} ${s.reflect} ${s.screen} ${s.tailwind} ${this.megaUsed[sd] ? 1 : 0}`);
		}
		const b = x => ['atk', 'def', 'spa', 'spd', 'spe', 'accuracy', 'evasion'].map(k => x[k] || 0).join(',');
		req.side.pokemon.forEach((m, idx) => {
			const [hp, max, status] = parseCondition(m.condition);
			const st = m.stats; const stats = [max, st.atk, st.def, st.spa, st.spd, st.spe].join(',');
			const active = m.active && !(req.forceSwitch && hp === 0) ? 1 : (m.active ? 1 : 0);
			const pp = {}; if (m.active && req.active) for (const mv of req.active[0].moves) pp[mv.id] = mv.pp ?? 0;
			const moves = m.moves.map(id => `${id}:${pp[id] ?? dex.moves.get(id).pp}`).join(',');
			const stone = dex.items.get(m.item); const mega = stone.megaStone ? (typeof stone.megaStone === 'string' ? stone.megaStone : Object.values(stone.megaStone)[0]) : '';
			const species = m.details.split(',')[0];
			out.push(`MON 0|${species}|${hp}|${max}|${status}|${stats}|${m.active ? b(this.boosts[this.side]) : '0,0,0,0,0,0,0'}|${m.item}|${m.ability || m.baseAbility}|${moves}|${active}|${mega}|${/-Mega/.test(species) ? 1 : 0}|${idx + 1}`);
		});
		let k = 0;
		for (const [nick, m] of this.oppMons) {
			out.push(`MON 1|${m.species}|${m.hp}|100|${m.status}|-|${nick === this.oppActive ? b(this.boosts[this.opp]) : '0,0,0,0,0,0,0'}|||${[...m.moves].join(',')}|${nick === this.oppActive ? 1 : 0}||${m.mega ? 1 : 0}|${++k}`);
		}
		// Unrevealed opponents from team preview are not added: the bot cannot know which 3 were brought.
		const a = req.active && req.active[0];
		const force = req.forceSwitch ? 1 : 0;
		const moves = a && !force ? a.moves.map(m => `${m.id}:${m.disabled || m.pp === 0 ? 1 : 0}`).join(',') : '';
		const switches = req.side.pokemon.map((m, i) => (!m.active && !m.condition.endsWith(' fnt') ? i + 1 : 0)).filter(Boolean).join(',');
		const trapped = a && (a.trapped || a.maybeTrapped) ? 1 : 0;
		out.push(`OPT ${force}|${trapped}|${moves}|${trapped && !force ? '' : switches}|${a && a.canMegaEvo ? 1 : 0}`);
		return out.join('\n') + '\n';
	}
}
function emptySide() { return {rocks: 0, spikes: 0, tspikes: 0, web: 0, reflect: 0, screen: 0, tailwind: 0}; }
function parseHP(s) { const [hp, status] = s.split(' '); if (hp === '0') return {hp: 0, status: ''}; const [a, b] = hp.split('/').map(Number); const out = {hp: Math.max(1, Math.round(100 * a / (b || 100)))}; if (status && status !== 'fnt') out.status = status; return out; }
function parseCondition(c) { if (c.endsWith(' fnt') || c.startsWith('0')) return [0, +(c.split('/')[1] || '1').split(' ')[0] || 1, '']; const [hp, st] = c.split(' '); const [a, b] = hp.split('/').map(Number); return [a, b, st || '']; }
function firstLegal(req) { if (req.forceSwitch) { const i = req.side.pokemon.findIndex(m => !m.active && !m.condition.endsWith(' fnt')); return `switch ${i + 1}`; } const k = req.active[0].moves.findIndex(m => !m.disabled); return `move ${k + 1}`; }

async function playGame(n, kinds, outdir, seedBase) {
	const teams = [makeTeam([seedBase, n, 1]), makeTeam([seedBase, n, 2])];
	const stream = new BattleStream();
	const streams = getPlayerStreams(stream);
	const names = kinds.map((k, i) => (k === 'rankone' ? `RankOne-${'AB'[i]}` : `Random-${'AB'[i]}`));
	const players = kinds.map((k, i) => {
		const side = `p${i + 1}`;
		return k === 'rankone' ? new RankOnePlayer(streams[side], side, names[i], +(process.env.RANKONE_BUDGET || 250)) : new RandomPlayerAI(streams[side], {seed: [seedBase, n, i, 9]});
	});
	const log = [];
	const spect = (async () => { for await (const chunk of streams.spectator) log.push(chunk); })();
	const runs = players.map(p => p.start());
	streams.omniscient.write(`>start ${JSON.stringify({formatid: FORMAT, seed: [seedBase, n, 3, 5]})}\n` +
		`>player p1 ${JSON.stringify({name: names[0], team: Teams.pack(teams[0])})}\n` +
		`>player p2 ${JSON.stringify({name: names[1], team: Teams.pack(teams[1])})}`);
	await Promise.all([spect, ...runs]);
	const text = log.join('\n');
	const win = (text.match(/\|win\|(.*)/) || [])[1] || 'tie';
	const turns = (text.match(/\|turn\|/g) || []).length;
	fs.mkdirSync(outdir, {recursive: true});
	fs.writeFileSync(path.join(outdir, `game${n}.log`), text);
	fs.writeFileSync(path.join(outdir, `game${n}.teams.txt`), teams.map((t, i) => `== ${names[i]}\n` + Teams.export(t)).join('\n'));
	return {n, win, turns, names};
}

(async () => {
	const [games = '2', k1 = 'rankone', k2 = 'rankone', outdir = 'out', seed = '2026'] = process.argv.slice(2);
	const results = [];
	for (let i = 1; i <= +games; i++) {
		const r = await playGame(i, [k1, k2], outdir, +seed);
		results.push(r); console.log(`game ${i}: winner=${r.win} turns=${r.turns}`);
	}
	fs.writeFileSync(path.join(outdir, 'summary.json'), JSON.stringify(results, null, 2));
})().catch(e => { console.error(e); process.exit(1); });
