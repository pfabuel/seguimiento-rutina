// Refresca los datos estáticos que genshin-db no incluye:
//  - Tablas de EXP por nivel (personajes y armas) desde AnimeGameData.
//  - Orden de talentos de cada personaje en Enka.Network (para importar por UID).
// Solo hace falta ejecutarlo si cambian (muy raro). Uso: npm run refresh-static
import { writeFileSync } from 'node:fs';

const AGD = 'https://gitlab.com/Dimbreath/AnimeGameData/-/raw/master/ExcelBinOutput';
const ENKA = 'https://raw.githubusercontent.com/EnkaNetwork/API-docs/master/store/characters.json';

const get = async (url) => {
  const r = await fetch(url);
  if (!r.ok) throw new Error(`${url} -> HTTP ${r.status}`);
  return r.json();
};

const avatar = await get(`${AGD}/AvatarLevelExcelConfigData.json`);
const weapon = await get(`${AGD}/WeaponLevelExcelConfigData.json`);
avatar.sort((a, b) => a.level - b.level);
weapon.sort((a, b) => a.level - b.level);
writeFileSync(new URL('./static/exp-tables.json', import.meta.url), JSON.stringify({
  source: 'AnimeGameData ExcelBinOutput (Avatar/WeaponLevelExcelConfigData)',
  characterExpPerLevel: avatar.map((x) => x.exp),
  weaponExpPerLevelByRarity: [0, 1, 2, 3, 4].map((r) => weapon.map((x) => x.requiredExps[r])),
}));

const enka = await get(ENKA);
const order = {};
for (const [k, v] of Object.entries(enka)) order[k] = { element: v.Element, skillOrder: v.SkillOrder };
writeFileSync(new URL('./static/enka-skill-order.json', import.meta.url), JSON.stringify(order));
console.log('Datos estáticos actualizados.');
