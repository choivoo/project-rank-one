// PROJECT RANK ONE V1.0 FINAL — independent opponent selection inference module.
// No network access. Inputs are observations, not claims about hidden opponent data.
export function inferOpponentSelection(party, observations = {}, temperature = 1) {
  if (!Array.isArray(party) || party.length !== 6 || new Set(party).size !== 6) throw new Error("Expected six distinct Pokémon IDs");
  if (!(temperature > 0)) throw new Error("temperature must be positive");
  const seen = new Set(observations.seen ?? []);
  const fainted = new Set(observations.fainted ?? []);
  const impossible = new Set(observations.excluded ?? []);
  for (const id of [...seen, ...fainted, ...impossible]) if (!party.includes(id)) throw new Error("Observation outside party");
  if ([...seen].some(id => impossible.has(id)) || [...fainted].some(id => impossible.has(id))) throw new Error("Conflicting observations");
  const required = new Set([...seen, ...fainted]);
  if (required.size > 3) throw new Error("More than three revealed battlers");
  const scores = observations.matchupScores ?? {};
  const combos = [];
  for (let a = 0; a < 4; a++) for (let b = a + 1; b < 5; b++) for (let c = b + 1; c < 6; c++) {
    const ids = [party[a], party[b], party[c]];
    if (ids.some(id => impossible.has(id)) || [...required].some(id => !ids.includes(id))) continue;
    const score = ids.reduce((sum, id) => sum + (Number.isFinite(scores[id]) ? scores[id] : 0), 0);
    combos.push({ ids, score });
  }
  if (!combos.length) throw new Error("No feasible selection");
  const peak = Math.max(...combos.map(x => x.score / temperature));
  const weights = combos.map(x => Math.exp(x.score / temperature - peak));
  const total = weights.reduce((a, b) => a + b, 0);
  const selections = combos.map((x, i) => ({ pokemon: x.ids, probability: weights[i] / total }));
  const marginals = Object.fromEntries(party.map(id => [id, selections.reduce((s, x) => s + (x.pokemon.includes(id) ? x.probability : 0), 0)]));
  return {
    selections, marginals,
    probabilitySum: selections.reduce((s, x) => s + x.probability, 0),
    marginalSum: Object.values(marginals).reduce((s, x) => s + x, 0),
    provenance: "heuristic-softmax",
    calibrated: false,
    warning: "Estimates are not official usage statistics or calibrated probabilities."
  };
}
