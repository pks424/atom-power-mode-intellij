// VS Code판 core/character.js 의 캐릭터 그림·안무를 src/main/resources/characters.json 으로 뽑는다.
// 사용: node tools/export-characters.js [character.js 경로]   (VS Code판에 캐릭터가 추가·수정되면 다시 돌린다)
// 안무의 자세 이름은 여기서 실제 값(그림·표정·위치…)으로 풀어 두어, Java 쪽은 재생만 한다.
'use strict';
const fs = require('fs'), path = require('path'), vm = require('vm');
const src = process.argv[2] || path.join(__dirname, '../../atom-power-mode/core/character.js');
const out = path.join(__dirname, '../src/main/resources/characters.json');

const END = 'window.__APM_PET = {';
const code = fs.readFileSync(src, 'utf8');
if (code.indexOf(END) < 0) throw new Error('character.js 의 끝부분 모양이 바뀌었다: ' + END);
const window = {};
vm.runInNewContext(code.replace(END, 'window.__RAW = { CHARS: CHARS, AP: AP }; ' + END), { window: window });
const CHARS = window.__RAW.CHARS, AP = window.__RAW.AP;

const px = list => (list || []).map(q => ({ r: q[0], c: q[1], v: q[2] }));
const mapValues = (o, f) => Object.keys(o || {}).reduce((m, k) => { m[k] = f(o[k]); return m; }, {});
// [자세, 박자, 이징, 점프, 회전, 덮어쓰기] → 한 덩어리. sx·dir 이 null 이면 「지금 값 그대로」
const seg = s => {
    const p = Object.assign({}, AP[s[0]], s[5]);
    return { pose: s[0], beats: s[1], ease: s[2], jump: s[3] || 0, spins: s[4] || 0, f: p.f, face: p.face,
        sq: p.sq, lean: p.lean, sx: p.sx == null ? null : p.sx, dir: p.dir == null ? null : p.dir };
};
const groom = g => g && {
    lift: px(g.lift),
    scenes: Object.keys(g).filter(k => k !== 'lift').reduce((m, k) => {
        const s = g[k];
        m[k] = { dy: s.dy || 0, open: !!s.open, arm: s.arm, paw: s.paw, ov: px(s.ov) };
        return m;
    }, {})
};
const data = mapValues(CHARS, c => ({
    w: c.w, gw: c.gw || 40, ox: c.ox || 16, tail: c.tail, jump: c.jump, line: c.line, bg: c.bg || 'g', pal: c.pal,
    head: c.head, body: c.body, face: mapValues(c.face, px), full: c.full || {}, fullBreath: c.fullBreath || 0,
    sqRows: c.sqRows, wag: px(c.wag), wagT: c.wagT || 1, pant: px(c.pant), backSwap: c.backSwap || '', backMarks: px(c.backMarks),
    groom: groom(c.groom), breath: c.breath, dances: c.R.map(list => list.map(seg)), one: mapValues(c.one, list => list.map(seg))
}));
fs.writeFileSync(out, '{\n' + Object.keys(data).map(k => JSON.stringify(k) + ':' + JSON.stringify(data[k])).join(',\n') + '\n}\n');
console.log(Object.keys(data).length + '종 → ' + out);
