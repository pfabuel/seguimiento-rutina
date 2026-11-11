// Pipeline de datos de Genshin Tracker.
// Lee genshin-db (en español), lo normaliza y escribe los JSON en app/src/main/assets/data/.
// Uso: npm install && npm run build
import { createRequire } from 'node:module';
import { mkdirSync, readFileSync, writeFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import path from 'node:path';

const require = createRequire(import.meta.url);
const gdb = require('genshin-db');
const gdbPkg = require('genshin-db/package.json');

const HERE = path.dirname(fileURLToPath(import.meta.url));
const OUT_DIR = process.env.OUT_DIR ?? path.join(HERE, '..', 'app', 'src', 'main', 'assets', 'data');
const readJson = (p) => JSON.parse(readFileSync(path.join(HERE, p), 'utf8'));

const ES = { resultLanguage: 'Spanish' };
const EN = { resultLanguage: 'English' };
const ALL = { matchCategories: true, verboseCategories: true };

// ---------------------------------------------------------------- utilidades
const clean = (s) => (s ?? '')
  .replace(/\{NON_BREAK_SPACE\}/g, ' ')
  .replace(/\{LAYOUT_[A-Z]+#([^}]*)\}/g, '$1')
  .replace(/<[^>]+>/g, '')
  .replace(/^#/, '')
  .trim();

const DAYS = { Lunes: 1, Martes: 2, 'Miércoles': 3, Jueves: 4, Viernes: 5, 'Sábado': 6, Domingo: 7 };
const WEAPON_TYPES = {
  WEAPON_SWORD_ONE_HAND: 'SWORD', WEAPON_CLAYMORE: 'CLAYMORE', WEAPON_POLE: 'POLEARM',
  WEAPON_BOW: 'BOW', WEAPON_CATALYST: 'CATALYST',
};
const ENKA_ELEMENTS = { Wind: 'Anemo', Rock: 'Geo', Electric: 'Electro', Grass: 'Dendro', Water: 'Hydro', Fire: 'Pyro', Ice: 'Cryo' };
const ELEMENTS = ['Pyro', 'Hydro', 'Anemo', 'Electro', 'Dendro', 'Cryo', 'Geo'];
const CHAR_ASC_LEVELS = [20, 40, 50, 60, 70, 80];
const MORA = 202;
const CROWN = 104319;
const costNames = new Map(); // id -> nombre (en español) visto en los costes, por si falta la ficha del material
const items = (list) => (list ?? []).map((x) => {
  if (x.name && !costNames.has(x.id)) costNames.set(x.id, x.name);
  return { id: x.id, count: x.count };
});

const fail = (msg) => { console.error(`ERROR: ${msg}`); process.exitCode = 1; throw new Error(msg); };

// ---------------------------------------------------------------- datos auxiliares
const expTables = readJson('static/exp-tables.json');
const enkaOrder = readJson('static/enka-skill-order.json');
const rolesSrc = readJson('curated/roles.json');
const buildsSrc = readJson('curated/builds-source.json');

// ---------------------------------------------------------------- personajes
const enNames = gdb.characters('names', { ...ALL, ...EN });
const enById = new Map(enNames.map((c) => [c.id, c.name]));
const charactersEs = gdb.characters('names', { ...ALL, ...ES });

const characters = [];
const enNameToId = new Map();

function talentBlock(t) {
  const talents = [];
  const add = (key, x) => x && talents.push({ key, name: clean(x.name), description: clean(x.description) });
  add('normal', t.combat1);
  add('skill', t.combat2);
  if (t.combatsp) add('special', t.combatsp);
  add('burst', t.combat3);
  const passives = ['passive1', 'passive2', 'passive3', 'passive4']
    .filter((k) => t[k])
    .map((k) => ({ name: clean(t[k].name), description: clean(t[k].description) }));
  const talentCosts = Object.entries(t.costs ?? {})
    .map(([k, v]) => ({ level: Number(k.replace('lvl', '')), items: items(v) }))
    .sort((a, b) => a.level - b.level);
  return { talents, passives, talentCosts };
}

function constellationBlock(k) {
  if (!k) return [];
  return [1, 2, 3, 4, 5, 6].map((n) => ({
    level: n,
    name: clean(k[`c${n}`]?.name),
    description: clean(k[`c${n}`]?.description),
    icon: k.images?.[`filename_c${n}`] ?? null,
  }));
}

function ascensionBlock(c) {
  return Object.entries(c.costs ?? {})
    .map(([k, v]) => {
      const phase = Number(k.replace('ascend', ''));
      return { phase, toLevel: CHAR_ASC_LEVELS[phase - 1], items: items(v) };
    })
    .sort((a, b) => a.phase - b.phase);
}

function rolesFor(enName) {
  const r = rolesSrc.characters[enName];
  if (r === undefined) fail(`curated/roles.json no tiene entrada para "${enName}" (usa [] si está pendiente)`);
  return r;
}

for (const c of charactersEs) {
  const enName = enById.get(c.id);
  if (!c.elementText || c.elementText === 'None' || !ELEMENTS.includes(c.elementText)) continue; // Viajero y avatares especiales
  const t = gdb.talents(enName, ES);
  const k = gdb.constellations(enName, ES);
  if (!t) fail(`Sin talentos para ${enName}`);
  const enka = enkaOrder[String(c.id)];
  characters.push({
    id: String(c.id),
    name: c.name,
    nameEn: enName,
    title: clean(c.title),
    description: clean(c.description),
    rarity: c.rarity,
    element: c.elementText,
    weaponType: WEAPON_TYPES[c.weaponType],
    weaponText: c.weaponText,
    region: c.region || 'Desconocida',
    affiliation: clean(c.affiliation),
    substat: c.substatText,
    birthday: c.birthday ?? '',
    version: c.version || '',
    icon: c.images?.filename_icon ?? null,
    splash: c.images?.filename_gachaSplash ?? null,
    traveler: false,
    roles: rolesFor(enName),
    ascension: ascensionBlock(c),
    ...talentBlock(t),
    constellations: constellationBlock(k),
    enka: { ids: [String(c.id)], skillOrder: enka?.skillOrder ?? [] },
  });
  enNameToId.set(enName, String(c.id));
}

// Viajero: una entrada por elemento (comparten ascensión; talentos/constelaciones por elemento)
const aether = gdb.characters('Aether', ES);
for (const el of ELEMENTS) {
  const enName = `Traveler (${el})`;
  const t = gdb.talents(enName, ES);
  if (!t) continue;
  const k = gdb.constellations(enName, ES);
  const enkaKeys = Object.entries(enkaOrder)
    .filter(([key, v]) => key.includes('-') && ENKA_ELEMENTS[v.element] === el)
    .map(([key]) => key);
  const id = `traveler-${el.toLowerCase()}`;
  characters.push({
    id,
    name: `Viajero (${el})`,
    nameEn: enName,
    title: clean(aether.title),
    description: clean(aether.description),
    rarity: 5,
    element: el,
    weaponType: 'SWORD',
    weaponText: aether.weaponText,
    region: 'Desconocida',
    affiliation: '',
    substat: aether.substatText,
    birthday: '',
    version: t.version || '1.0',
    icon: 'UI_AvatarIcon_PlayerGirl',
    splash: 'UI_Gacha_AvatarImg_PlayerGirl',
    traveler: true,
    roles: rolesFor(enName),
    ascension: ascensionBlock(aether),
    ...talentBlock(t),
    constellations: constellationBlock(k),
    enka: { ids: enkaKeys, skillOrder: enkaKeys.length ? enkaOrder[enkaKeys[0]].skillOrder : [] },
  });
  enNameToId.set(enName, id);
}
characters.sort((a, b) => a.name.localeCompare(b.name, 'es'));

// ---------------------------------------------------------------- armas
const weaponsEs = gdb.weapons('names', { ...ALL, ...ES });
const weaponEnById = new Map(gdb.weapons('names', { ...ALL, ...EN }).map((w) => [w.id, w.name]));
const formatSubstat = (type, value) => {
  if (!type || value == null) return null;
  if (type === 'FIGHT_PROP_ELEMENT_MASTERY') return String(Math.round(value));
  return `${(value * 100).toFixed(1).replace('.', ',')}%`;
};
const weapons = weaponsEs.map((w) => {
  const maxLevel = w.rarity <= 2 ? 70 : 90;
  const maxStats = w.stats ? w.stats(maxLevel, '+') : null;
  const ascension = Object.entries(w.costs ?? {})
    .map(([k, v]) => {
      const phase = Number(k.replace('ascend', ''));
      return { phase, toLevel: CHAR_ASC_LEVELS[phase - 1], items: items(v) };
    })
    .sort((a, b) => a.phase - b.phase);
  return {
    id: String(w.id),
    name: w.name,
    nameEn: weaponEnById.get(w.id),
    rarity: w.rarity,
    weaponType: WEAPON_TYPES[w.weaponType],
    weaponText: w.weaponText,
    description: clean(w.description),
    baseAtk: Math.round(w.baseAtkValue ?? 0),
    maxAtk: Math.round(maxStats?.attack ?? 0),
    maxLevel,
    substat: w.mainStatText || null,
    substatBase: w.baseStatText || null,
    substatMax: formatSubstat(w.mainStatType, maxStats?.specialized),
    passiveName: clean(w.effectName) || null,
    passiveR1: w.r1 ? clean(w.r1.description) : null,
    passiveR5: w.r5 ? clean(w.r5.description) : null,
    version: w.version || '',
    icon: w.images?.filename_icon ?? null,
    ascension,
  };
}).sort((a, b) => b.rarity - a.rarity || a.name.localeCompare(b.name, 'es'));
// Hay armas duplicadas con el mismo nombre (p. ej. "Prized Isshin Blade"): nos quedamos con una.
const seenWeaponNames = new Set();
for (let i = weapons.length - 1; i >= 0; i--) {
  const key = weapons[i].name;
  if (seenWeaponNames.has(key)) weapons.splice(i, 1); else seenWeaponNames.add(key);
}

// ---------------------------------------------------------------- materiales
const EXP_BOOKS = [{ id: 104003, exp: 20000 }, { id: 104002, exp: 5000 }, { id: 104001, exp: 1000 }];
const WEAPON_ORES = [{ id: 104013, exp: 10000 }, { id: 104012, exp: 2000 }, { id: 104011, exp: 400 }];
// genshin-db no incluye este objeto (versión 6.0+): se añade a mano.
const MASTERLESS_STELLA = gdb.materials('Masterless Stella Fortuna', ES) ?? {
  id: 'masterless-stella',
  name: 'Estrella Fugaz sin Dueño (Masterless Stella Fortuna)',
  rarity: 5,
  typeText: 'Material de nivel de personaje (niveles 95 y 100)',
  images: {},
  sources: ['Se obtiene al conseguir constelaciones de más de un personaje que ya está en C6'],
  manual: true,
};

const usage = new Map(); // id -> { characters:Set, weapons:Set, kinds:Set }
const mark = (id, who, kind, isWeapon) => {
  if (!usage.has(id)) usage.set(id, { characters: new Set(), weapons: new Set(), kinds: new Set() });
  const u = usage.get(id);
  (isWeapon ? u.weapons : u.characters).add(who);
  u.kinds.add(kind);
};

const matById = new Map(gdb.materials('names', { ...ALL, ...ES }).map((m) => [m.id, m]));
// Si genshin-db aún no tiene la ficha de un material nuevo, se deduce su tipo por el rango de id.
const guessMat = (id) => {
  const p = Math.floor(Number(id) / 1000);
  if (p === 101) return { category: 'EXCHANGE', typeText: '' };
  if (p === 112) return { typeText: 'Material de mejora de personaje y arma' };
  if (p === 113) return { typeText: 'Material de mejora de personaje' };
  return null;
};
const mat = (id) => matById.get(Number(id)) ?? guessMat(id);

for (const c of characters) {
  for (const ph of c.ascension) {
    for (const it of ph.items) {
      const m = mat(it.id);
      let kind;
      if (it.id === MORA) kind = 'MORA';
      else if (m?.category === 'EXCHANGE' || /^Objeto típico/.test(m?.typeText ?? '')) kind = 'LOCAL_SPECIALTY';
      else if (/ascensión de personaje/.test(m?.typeText ?? '')) kind = 'GEM';
      else if (/y arma/.test(m?.typeText ?? '')) kind = 'COMMON';
      else kind = 'BOSS';
      mark(it.id, c.id, kind, false);
    }
  }
  for (const lv of c.talentCosts) {
    for (const it of lv.items) {
      const m = mat(it.id);
      let kind;
      if (it.id === MORA) kind = 'MORA';
      else if (it.id === CROWN) kind = 'CROWN';
      else if (m?.dropDomainName) kind = 'TALENT_BOOK';
      else if (/y arma/.test(m?.typeText ?? '')) kind = 'COMMON';
      else kind = 'WEEKLY_BOSS';
      mark(it.id, c.id, kind, false);
    }
  }
}
for (const w of weapons) {
  for (const ph of w.ascension) {
    // Orden de genshin-db: Mora, material de dominio, drop de élite, drop común.
    const nonMora = ph.items.filter((x) => x.id !== MORA);
    ph.items.forEach((it) => {
      let kind;
      if (it.id === MORA) kind = 'MORA';
      else if (mat(it.id)?.dropDomainName) kind = 'WEAPON_DOMAIN';
      else if (nonMora.indexOf(it) === nonMora.length - 1) kind = 'COMMON';
      else kind = 'ELITE';
      mark(it.id, w.id, kind, true);
    });
  }
}
for (const b of EXP_BOOKS) mark(b.id, '*', 'EXP_BOOK', false);
for (const o of WEAPON_ORES) mark(o.id, '*', 'WEAPON_ORE', true);
if (MASTERLESS_STELLA) mark(MASTERLESS_STELLA.id, '*', 'SPECIAL', false);

const domainsById = new Map(gdb.domains('names', { ...ALL, ...ES }).map((d) => [d.id, d]));
const KIND_PRIORITY = ['MORA', 'EXP_BOOK', 'WEAPON_ORE', 'CROWN', 'SPECIAL', 'TALENT_BOOK', 'WEAPON_DOMAIN', 'GEM', 'BOSS', 'WEEKLY_BOSS', 'LOCAL_SPECIALTY', 'ELITE', 'COMMON'];
const materials = [];
for (const [id, u] of usage) {
  let m = id === MASTERLESS_STELLA?.id ? MASTERLESS_STELLA : matById.get(Number(id));
  if (!m) {
    console.warn(`AVISO: el material ${id} (${costNames.get(id)}) no tiene ficha en genshin-db; se usa un registro mínimo.`);
    m = { id, name: costNames.get(id) ?? `Material ${id}`, images: { filename_icon: `UI_ItemIcon_${id}` }, sources: [] };
  }
  const kind = KIND_PRIORITY.find((k) => u.kinds.has(k));
  const domain = m.dropDomainId ? domainsById.get(m.dropDomainId) : null;
  const localRegion = kind === 'LOCAL_SPECIALTY' ? ((m.typeText ?? '').match(/^Objeto típico de (.+)$/)?.[1] ?? null) : null;
  materials.push({
    id: String(id),
    name: m.name,
    rarity: m.rarity ?? 1,
    kind,
    typeText: m.typeText ?? '',
    icon: m.images?.filename_icon ?? null,
    sortRank: m.sortRank ?? 0,
    sources: (m.sources ?? []).map(clean).filter((s) => s && !s.includes('{0}')),
    days: (m.daysOfWeek ?? []).map((d) => DAYS[d]).filter(Boolean),
    domain: m.dropDomainName ? {
      name: clean(m.dropDomainName),
      region: domain?.regionName ?? null,
      entrance: domain?.entranceName ?? null,
    } : null,
    region: localRegion ?? domain?.regionName ?? null,
    usedByCharacters: [...u.characters].filter((x) => x !== '*'),
    usedByWeapons: [...u.weapons].filter((x) => x !== '*'),
  });
}
// Grupos de calidad (para gemas, drops comunes, libros): misma familia = ids consecutivos con mismo tipo.
materials.sort((a, b) => KIND_PRIORITY.indexOf(a.kind) - KIND_PRIORITY.indexOf(b.kind) || a.sortRank - b.sortRank || Number(a.id) - Number(b.id));

// ---------------------------------------------------------------- builds
const artifactEs = (enName) => {
  const a = gdb.artifacts(enName, { ...ES, queryLanguages: ['English'] });
  if (!a) fail(`builds: set de artefactos desconocido "${enName}"`);
  return a.name;
};
const weaponRef = (enName) => {
  const w = weapons.find((x) => x.nameEn === enName);
  if (!w) fail(`builds: arma desconocida "${enName}"`);
  return { id: w.id, name: w.name, rarity: w.rarity };
};
const charRef = (enName) => {
  const id = enNameToId.get(enName);
  if (!id) fail(`builds: personaje desconocido "${enName}"`);
  return id;
};
const builds = {
  fuente: buildsSrc.fuente,
  versionJuego: buildsSrc.versionJuego,
  characters: {},
};
for (const [enName, b] of Object.entries(buildsSrc.characters)) {
  const id = charRef(enName);
  builds.characters[id] = {
    artifactSets: (b.sets ?? []).map((s) => ({
      pieces: s.pieces.map(([set, n]) => ({ set: artifactEs(set), count: n })),
      note: s.note ?? '',
    })),
    mainStats: b.mainStats ?? null,
    substats: b.substats ?? [],
    weapons: {
      fiveStar: (b.weapons?.['5'] ?? []).map(weaponRef),
      fourStar: (b.weapons?.['4'] ?? []).map(weaponRef),
      f2p: (b.weapons?.f2p ?? []).map(weaponRef),
    },
    talentPriority: b.talentPriority ?? '',
    teams: (b.teams ?? []).map((t) => t.map(charRef)),
    notes: b.notes ?? '',
  };
}

// ---------------------------------------------------------------- progresión
const progression = {
  characterAscensionLevels: CHAR_ASC_LEVELS,
  weaponAscensionLevels: CHAR_ASC_LEVELS,
  characterExpPerLevel: expTables.characterExpPerLevel, // índice 0 = EXP para pasar de 1 a 2
  weaponExpPerLevelByRarity: expTables.weaponExpPerLevelByRarity,
  expBooks: EXP_BOOKS.map((b) => ({ id: String(b.id), exp: b.exp })),
  weaponOres: WEAPON_ORES.map((o) => ({ id: String(o.id), exp: o.exp })),
  moraPerCharacterExp: 0.2,
  moraPerWeaponExp: 0.1,
  // Desde la versión 6.0: niveles 95 y 100 con la Estrella Fugaz sin Dueño.
  extraLevels: MASTERLESS_STELLA ? [
    { level: 95, itemId: String(MASTERLESS_STELLA.id), count: 1 },
    { level: 100, itemId: String(MASTERLESS_STELLA.id), count: 2 },
  ] : [],
  resin: {
    max: 200,
    minutesPerResin: 8,
    talentDomain: 20,
    weaponDomain: 20,
    normalBoss: 40,
    weeklyBossDiscounted: 30,
    weeklyBoss: 60,
    weeklyBossDiscountedRuns: 3,
    leyLine: 20,
    // Rendimientos MEDIOS APROXIMADOS por ejecución a Nivel de Mundo 8-9 (orientativos, editables).
    approxYield: {
      talentDomainGreenEquivalent: 10.2, // 1 libro morado = 3 azules = 9 verdes
      weaponDomainGreenEquivalent: 12.5,  // 1 dorado = 3 morados = 9 azules = 27 verdes
      normalBossMaterials: 2.5,
      weeklyBossMaterials: 1.5,
      expPerLeyLine: 95000,
      moraPerLeyLine: 60000,
    },
  },
};

// ---------------------------------------------------------------- meta + escritura
const gameVersion = (gdbPkg.description.match(/v(\d+\.\d+)/) ?? [])[1] ?? 'desconocida';
const meta = {
  gameVersion,
  generatedAt: new Date().toISOString(),
  source: `genshin-db ${gdbPkg.version}`,
  imageBaseUrl: 'https://gi.yatta.moe/assets/UI/',
  imageFallbackUrl: 'https://enka.network/ui/',
  counts: { characters: characters.length, weapons: weapons.length, materials: materials.length },
};

mkdirSync(OUT_DIR, { recursive: true });
const write = (name, data) => writeFileSync(path.join(OUT_DIR, name), JSON.stringify(data));
write('meta.json', meta);
write('characters.json', characters);
write('weapons.json', weapons);
write('materials.json', materials);
write('progression.json', progression);
write('builds.json', builds);

console.log(`Datos generados en ${OUT_DIR}`);
console.log(`Versión del juego: ${gameVersion} · ${characters.length} personajes · ${weapons.length} armas · ${materials.length} materiales · ${Object.keys(builds.characters).length} builds`);
const pendingRoles = characters.filter((c) => c.roles.length === 0).map((c) => c.name);
if (pendingRoles.length) console.log(`Roles pendientes (${pendingRoles.length}): ${pendingRoles.join(', ')}`);
