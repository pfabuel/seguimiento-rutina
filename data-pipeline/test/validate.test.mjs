// Tests de validación de los datos generados (apartado 3 del encargo).
// Ejecuta antes `npm run build`. Uso: npm test
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';

const load = (f) => JSON.parse(readFileSync(new URL(`../../app/src/main/assets/data/${f}`, import.meta.url), 'utf8'));
const characters = load('characters.json');
const weapons = load('weapons.json');
const materials = load('materials.json');
const progression = load('progression.json');
const meta = load('meta.json');
const matById = new Map(materials.map((m) => [m.id, m]));
const MORA = '202';

/** Suma todos los ítems de una lista de fases, agrupando por tipo y rareza. */
function summarize(phases) {
  const byKind = {};
  let mora = 0;
  for (const ph of phases) {
    for (const it of ph.items) {
      const id = String(it.id);
      if (id === MORA) { mora += it.count; continue; }
      const m = matById.get(id);
      assert.ok(m, `material ${id} sin ficha`);
      byKind[m.kind] ??= {};
      byKind[m.kind][m.rarity] = (byKind[m.kind][m.rarity] ?? 0) + it.count;
    }
  }
  return { byKind, mora };
}
const total = (o) => Object.values(o ?? {}).reduce((a, b) => a + b, 0);
const byRarityAsc = (o) => Object.keys(o ?? {}).sort().map((k) => o[k]);

const standard = characters.filter((c) => !c.traveler);
const furina = characters.find((c) => c.nameEn === 'Furina');

test('meta incluye gameVersion y generatedAt', () => {
  assert.match(meta.gameVersion, /^\d+\.\d+$/);
  assert.ok(!Number.isNaN(Date.parse(meta.generatedAt)));
});

test('hay datos suficientes', () => {
  assert.ok(characters.length >= 100, 'personajes');
  assert.ok(weapons.length >= 200, 'armas');
  assert.ok(characters.every((c) => c.name && c.element && c.weaponType && c.rarity), 'campos básicos');
});

test('5★ estándar (Furina) de 1 a 90: ascensión', () => {
  assert.equal(furina.rarity, 5);
  assert.equal(furina.ascension.length, 6);
  const { byKind, mora } = summarize(furina.ascension);
  assert.deepEqual(byRarityAsc(byKind.GEM), [1, 9, 9, 6], 'gemas: 1 astilla + 9 fragmentos + 9 trozos + 6 gemas');
  assert.equal(total(byKind.BOSS), 46, 'material de jefe');
  assert.equal(total(byKind.LOCAL_SPECIALTY), 168, 'especialidades locales');
  assert.deepEqual(byRarityAsc(byKind.COMMON), [18, 30, 36], 'drops comunes por calidad');
  assert.equal(mora, 420000, 'Mora');
});

test('5★ estándar (Furina): talento de 1 a 10', () => {
  assert.equal(furina.talentCosts.length, 9);
  const { byKind, mora } = summarize(furina.talentCosts);
  assert.deepEqual(byRarityAsc(byKind.TALENT_BOOK), [3, 21, 38], 'libros');
  assert.deepEqual(byRarityAsc(byKind.COMMON), [6, 22, 31], 'drops comunes');
  assert.equal(total(byKind.WEEKLY_BOSS), 6, 'jefe semanal');
  assert.equal(total(byKind.CROWN), 1, 'Corona');
  assert.equal(mora, 1652500, 'Mora');
});

test('todos los personajes (salvo el Viajero) cumplen las mismas sumas', () => {
  const bad = [];
  for (const c of standard) {
    const a = summarize(c.ascension);
    const t = summarize(c.talentCosts);
    const ok = a.mora === 420000 && total(a.byKind.GEM) === 25 && total(a.byKind.BOSS) === 46
      && total(a.byKind.LOCAL_SPECIALTY) === 168 && total(a.byKind.COMMON) === 84
      && t.mora === 1652500 && total(t.byKind.TALENT_BOOK) === 62 && total(t.byKind.WEEKLY_BOSS) === 6
      && total(t.byKind.CROWN) === 1 && total(t.byKind.COMMON) === 59;
    if (!ok) bad.push(c.nameEn);
  }
  assert.deepEqual(bad, []);
});

test('EXP de personaje 1→90 = 8.362.650 (≈ 419 Experiencias del héroe)', () => {
  const sum = progression.characterExpPerLevel.slice(0, 89).reduce((a, b) => a + b, 0);
  assert.equal(sum, 8362650);
});

test('los materiales de dominio tienen días de la semana', () => {
  const withDomain = materials.filter((m) => m.kind === 'TALENT_BOOK' || m.kind === 'WEAPON_DOMAIN');
  assert.ok(withDomain.length > 50);
  for (const m of withDomain) assert.equal(m.days.length, 3, `${m.name} debería abrir 3 días`);
});

test('armas 5★ tienen 6 fases de ascensión y pasiva R1/R5', () => {
  for (const w of weapons.filter((x) => x.rarity === 5)) {
    assert.equal(w.ascension.length, 6, w.name);
    assert.ok(w.passiveR1 && w.passiveR5, w.name);
  }
});
