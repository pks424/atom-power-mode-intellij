package com.pks424.powermode;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

/**
 * 콤보 캐릭터 한 마리. VS Code판 core/character.js 의 재생 엔진을 옮긴 것이다.
 * 그림과 안무는 characters.json(tools/export-characters.js 가 VS Code판에서 추출)에 있고 여기서는 재생만 한다.
 * 좌표 단위는 「칸」: 발바닥이 y=-1, 무대 가운데가 x=0. 시각은 모두 밀리초.
 */
final class Pet {
    // ---------- characters.json 모양 ----------
    /** 덧그리는 칸: 그림의 r 행 c 열을 v 로 바꾼다 */
    record Px(int r, int c, char v) {}
    /** 안무 한 구간. f 그림 · face 표정 · sq 몸 눌림/늘림 · sx 좌우 위치 · dir 보는 방향(sx·dir 이 null 이면 그대로) */
    record Seg(String pose, double beats, String ease, double jump, double spins,
               String f, String face, double sq, double lean, Double sx, Integer dir) {}
    record Scene(int dy, boolean open, int[][] arm, int[] paw, List<Px> ov) {}
    record Groom(List<Px> lift, Map<String, Scene> scenes) {}
    /** 불: at 입의 {행, 열}, art 는 작은 불 → 중간 → 큰 불 두 장 */
    record Breath(int[] at, Map<java.lang.Character, String> pal, List<List<String>> art) {}
    record Character(int w, int gw, int ox, int tail, double jump, String line, char bg, Map<java.lang.Character, String> pal,
                     List<String> head, Map<String, List<String>> body, Map<String, List<Px>> face,
                     Map<String, List<String>> full, int fullBreath, int[] sqRows, List<Px> wag, double wagT, List<Px> pant,
                     String backSwap, List<Px> backMarks, Groom groom, Breath breath, List<List<Seg>> dances, Map<String, List<Seg>> one) {}

    static final Map<String, Character> ALL = load();

    private static Map<String, Character> load() {
        try (Reader in = new InputStreamReader(Pet.class.getResourceAsStream("/characters.json"), StandardCharsets.UTF_8)) {
            return new Gson().fromJson(in, new TypeToken<Map<String, Character>>() {}.getType());
        } catch (java.io.IOException e) {
            throw new IllegalStateException("characters.json 을 읽지 못했다", e);
        }
    }

    private static final double TAU = Math.PI * 2, SWEAT_T = 0.6;   // 땀방울이 흘러내리는 시간(초)
    private static final int STAGE_H = 40, FLOOR = 3;               // 무대 높이(칸), 바닥 아래 여백(칸)
    private static final int[][] SIDES = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
    private static final String[] HEART = {"pp.pp", "ppppp", ".ppp.", "..p.."};
    // 그루밍 장면 순서와 초: 앞발 들기 → 핥기 ×3 → 귀·이마·볼 쓸기 ×2
    private static final String[] GROOM_ORDER = {"raise", "lick", "up", "lick", "up", "lick", "up", "ear", "brow", "cheek", "ear", "brow", "cheek"};
    private static final double[] GROOM_SEC = {.35, .16, .16, .16, .16, .16, .16, .14, .12, .18, .14, .12, .18};

    private final Character ch;
    private final double idleMs;

    // 춤 상태. seg 가 null 이면 앉아 있거나(active) 조는 중
    private Seg seg;
    private List<Seg> queue = List.of();   // 단발 동작의 남은 구간
    private boolean active, one;
    private int combo, danceLevel, danceIndex = -1, dir = 1;
    private double t, segSec, sq, sx, lean, fromSq, fromSx, fromLean, air, airFrom, spin, spinFrom, spinTo;
    private double energy, sweat;          // energy: 태엽. 치는 동안 감기고 저절로 풀린다
    private double lastFrame, lastKey;
    private boolean running;
    private final ArrayDeque<Double> keyTimes = new ArrayDeque<>();
    private final List<double[]> hearts = new ArrayList<>();   // {x, y, vx, vy, life}

    Pet(String id, double idleMs) {
        this.ch = ALL.getOrDefault(id, ALL.get("cat"));
        this.idleMs = idleMs;
    }

    int stageWidth() { return ch.gw; }

    static int stageHeight() { return STAGE_H; }

    /** 키 하나마다 부른다. key 는 Enter·Backspace 만 특별하고 나머지는 춤을 이어 가게만 한다 */
    void key(String key, int combo, boolean milestone, double now) {
        active = true;
        this.combo = combo;
        lastKey = now;
        keyTimes.add(now);
        energy = Math.min(1.6, energy + 0.35);
        if (milestone) {
            playOne("bow", now);
            heartBurst(10);
        } else if (key.equals("Backspace")) {
            playOne("Backspace", now);
            sweat = SWEAT_T;
        } else if (key.equals("Enter")) {
            playOne("Enter", now);
        } else if (seg == null) {
            nextSeg();
        }
        if (!running) {
            running = true;
            lastFrame = now;
        }
    }

    /** 한 프레임 진행. 졸아서 자세가 가라앉으면 false(더 그릴 것이 없다) */
    boolean step(double now) {
        if (!running) return false;
        if (active && now - lastKey >= idleMs) {   // 졸고 나면 안무를 처음부터
            active = false;
            danceLevel = 0;
            danceIndex = -1;
        }
        double dt = Math.min(0.05, Math.max(0.001, (now - lastFrame) / 1000));
        lastFrame = now;
        running = update(dt, now);
        return running;
    }

    // ---------- 춤 ----------
    private int level() { return combo < 30 ? 0 : combo < 60 ? 1 : combo < 100 ? 2 : 3; }

    /** 최근 2초 타자 속도로 정한 한 박자(초). 빠를수록 짧다 */
    private double beatSec(double now) {
        while (!keyTimes.isEmpty() && now - keyTimes.peek() > 2000) keyTimes.poll();
        return Math.max(0.34, Math.min(0.62, 0.62 - 0.045 * keyTimes.size() / 2));
    }

    private void playOne(String name, double now) {
        List<Seg> list = ch.one.get(name);
        queue = list.subList(1, list.size());
        one = true;
        start(list.get(0));
    }

    private void start(Seg s) {
        seg = s;
        t = 0;
        segSec = 0;
        airFrom = air;
        fromSq = sq;
        fromSx = sx;
        fromLean = lean;
        if (s.dir != null) dir = s.dir;
        spinFrom = spin;   // 도중에 끊긴 회전도 앞쪽으로 마저 돈다
        spinTo = Math.ceil(spin / TAU - 1e-3) * TAU + s.spins * TAU;
    }

    private void nextSeg() {
        if (!queue.isEmpty()) {
            Seg s = queue.get(0);
            queue = queue.subList(1, queue.size());
            one = true;
            start(s);
            return;
        }
        one = false;
        if (energy <= 0 || !active) {   // 태엽이 다 풀리면 앉아서 기다린다
            seg = null;
            return;
        }
        if (level() != danceLevel) {
            danceLevel = level();
            danceIndex = -1;
        }
        List<Seg> dance = ch.dances.get(danceLevel);
        danceIndex = (danceIndex + 1) % dance.size();
        Seg s = dance.get(danceIndex);
        start(s);
        if (danceLevel == 3 && s.pose.equals("happy") && s.ease.equals("back")) heartBurst(5);
    }

    private static double ease(String name, double t) {
        return switch (name) {
            case "io" -> t < .5 ? 2 * t * t : 1 - Math.pow(-2 * t + 2, 2) / 2;
            case "out" -> 1 - Math.pow(1 - t, 3);
            case "snap" -> 1 - Math.pow(1 - Math.min(1, t / 0.3), 3);
            case "back" -> 1 + 2.70158 * Math.pow(t - 1, 3) + 1.70158 * Math.pow(t - 1, 2);
            case "hold" -> 1;
            default -> t;
        };
    }

    private boolean update(double dt, double now) {
        energy = Math.max(0, energy - dt * 0.9);
        sweat = Math.max(0, sweat - dt);
        hearts.removeIf(h -> {
            h[0] += h[2] * dt;
            h[1] += h[3] * dt;
            h[4] -= dt;
            return h[4] <= 0;
        });
        if (seg != null) {
            Seg s = seg;
            t = Math.min(1, t + dt / (s.beats * (one ? 0.5 : beatSec(now))));
            segSec += dt;
            double e = ease(s.ease, t);
            sq = fromSq + (s.sq - fromSq) * e;
            sx = s.sx == null ? fromSx : fromSx + (s.sx - fromSx) * e;
            lean = fromLean + (s.lean - fromLean) * e;
            air = s.jump * ch.jump * 4 * t * (1 - t) + airFrom * Math.pow(1 - t, 2);
            spin = spinFrom + (spinTo - spinFrom) * ease("out", t);
            if (t >= 1) nextSeg();
            return true;
        }
        // 앉거나(sq 0) 졸면서(sq -1) 가운데로 돌아온다
        double f = Math.min(1, dt * 6), restSq = active ? 0 : -1;
        sq += (restSq - sq) * f;
        sx -= sx * f;
        lean -= lean * f;
        air = 0;
        boolean settled = Math.abs(restSq - sq) <= 0.02 && Math.abs(sx) <= 0.02 && Math.abs(lean) <= 0.02;
        return active || !settled || !hearts.isEmpty() || sweat > 0;
    }

    private void heartBurst(int n) {
        for (int i = 0; i < n; i++) {
            hearts.add(new double[]{(Math.random() - 0.5) * 16, -18, (Math.random() - 0.5) * 12, -6 - Math.random() * 4, 1.2 + Math.random() * 0.6});
        }
    }

    // ---------- 그림 ----------
    /** 머리 오른쪽 위 칸(Zzz·땀방울 자리)과, 칸 → 색(ARGB) 지도 */
    record Picture(Map<Long, Integer> cells, int headX, int headY) {}

    static long cell(int x, int y) { return ((long) x << 32) | (y & 0xffffffffL); }

    /** 지금 자세의 그림. sec 은 깜빡임·꼬리처럼 되풀이되는 움직임의 시각(초) */
    Picture picture(double sec) {
        String frame = seg != null ? seg.f : "sit", face = seg != null ? seg.face : active ? null : "blink";
        boolean still = frame.equals("nap") || frame.equals("groom");
        List<Px> extra = new ArrayList<>();
        if (active && !still) {   // 꼬리. 웅크려 노려볼 땐 빠르게
            double wagT = seg != null && seg.pose.equals("crouch") ? Math.min(ch.wagT, 0.15) : ch.wagT;
            if ((long) (sec / wagT) % 2 == 1) extra.addAll(ch.wag);
        }
        if (active && face == null && (long) (sec / 0.25) % 2 == 1) extra.addAll(ch.pant);   // 헥헥
        if (face == null && sec % 3.8 < 0.13) face = "blink";

        double squash = frame.equals("nap") ? (long) (sec / 1.2) % 2 : sq;   // 낮잠은 천천히 숨쉬기
        List<String> whole = null;   // 머리·몸으로 나뉘지 않은 통그림
        if (frame.equals("walk")) {   // 2칸 움직일 때마다 발을 바꿔 디딘다. 제자리 빙글은 시간으로
            long step = (long) (Math.abs(sx) / 2) + (seg.pose.equals("chase") ? (long) (sec / 0.12) : 0);
            frame = step % 2 == 1 ? "walkA" : "walkB";
        } else if (frame.equals("groom") && ch.groom != null) {
            whole = groomRows();
        } else {
            whole = ch.full.get(frame);
        }

        boolean back = Math.cos(spin) < 0;
        List<char[]> rows;
        if (whole != null) {
            rows = toRows(whole);
            if (Math.round(squash) > 0) rows.add(ch.fullBreath, rows.get(ch.fullBreath).clone());
        } else {
            rows = toRows(ch.head);
            rows.addAll(toRows(ch.body.getOrDefault(frame, ch.body.get("sit"))));
            if (back) {   // 뒷모습: 얼굴을 지우고 등 무늬를 그린다
                for (char[] row : rows) {
                    for (int c = 0; c < row.length; c++) if (ch.backSwap.indexOf(row[c]) >= 0) row[c] = ch.bg;
                }
                overlay(rows, ch.backMarks, 0);
            } else if (face != null) {
                overlay(rows, ch.face.get(face), 0);
            }
            overlay(rows, extra, 0);
            squash(rows, (int) Math.round(squash));
        }
        return project(rows, back, "fire".equals(face) && Math.cos(spin) > .9 ? flame(sec) : List.of());
    }

    /** 몸 행을 빼서 누르거나(n < 0) 복제해서 늘인다(n > 0) */
    private void squash(List<char[]> rows, int n) {
        int body = ch.head.size(), first = body + ch.sqRows[0];
        IntStream.of(ch.sqRows).limit(Math.max(0, -n)).boxed().sorted(Collections.reverseOrder()).forEach(r -> rows.remove(body + r));
        for (int i = 0; i < Math.min(3, n); i++) rows.add(first, rows.get(first).clone());
    }

    /** 불 뿜는 구간의 진행에 맞는 불 그림: 커졌다가 일렁이고 끝에서 사그라든다 */
    private List<String> flame(double sec) {
        return ch.breath.art.get(t < .06 || t > .94 ? 0 : t < .14 || t > .86 ? 1 : 2 + (int) ((long) (sec / 0.09) % 2));
    }

    /** 행 그림을 무대 칸에 옮긴다: 회전은 가로를 눌러서, 기울기는 윗행을 옆으로 밀어서 나타내고 둘레에 외곽선을 두른다 */
    private Picture project(List<char[]> rows, boolean back, List<String> flame) {
        int w = ch.w, h = rows.size(), lift = (int) Math.round(air);
        int nw = (int) Math.max(2, Math.round(w * Math.abs(Math.cos(spin))));
        int left = (int) -Math.round(nw / 2.0) + (int) Math.round(sx);
        boolean flip = (ch.tail != 0 && dir == ch.tail) != back;
        Map<Long, Integer> cells = new HashMap<>();
        for (int r = 0; r < h; r++) {
            int fromFloor = h - 1 - r, shift = (int) Math.round(lean * fromFloor / h);
            for (int i = 0; i < nw; i++) {
                int c = (int) ((i + 0.5) / nw * w);
                char v = rows.get(r)[flip ? w - 1 - c : c];
                if (v != '.') cells.put(cell(left + i + shift, -1 - fromFloor - lift), Color.decode(ch.pal.get(v)).getRGB());
            }
        }
        int line = Color.decode(ch.line).getRGB();
        for (long k : cells.keySet().toArray(new Long[0])) {
            for (int[] d : SIDES) cells.putIfAbsent(cell((int) (k >> 32) + d[0], (int) k + d[1]), line);
        }
        for (int j = 0; j < flame.size(); j++) {   // 불: 외곽선 없이 입 앞 칸에 붙인다(그림은 왼쪽을 보고 있어 왼쪽으로 뻗는다)
            String row = flame.get(j);
            int y = ch.breath.at[0] - h - lift + j - flame.size() / 2;
            for (int i = 0; i < row.length(); i++) {
                int c = ch.breath.at[1] - row.length() + i;
                if (row.charAt(i) != '.') cells.put(cell(left + (flip ? w - 1 - c : c), y), Color.decode(ch.breath.pal.get(row.charAt(i))).getRGB());
            }
        }
        return new Picture(cells, left + nw - 4, -h + 1 - lift);
    }

    /** 그루밍의 지금 장면을 통그림으로 만든다: 고개 숙이기 → 감은 눈 → 앞다리와 둘레 선 → 혀 */
    private List<String> groomRows() {
        double left = segSec % IntStream.range(0, GROOM_SEC.length).mapToDouble(i -> GROOM_SEC[i]).sum();
        int i = 0;
        while (i < GROOM_SEC.length - 1 && left >= GROOM_SEC[i]) left -= GROOM_SEC[i++];
        Scene s = ch.groom.scenes.get(GROOM_ORDER[i]);

        List<String> base = new ArrayList<>(Collections.nCopies(s.dy, ".".repeat(ch.w)));
        base.addAll(ch.head);
        List<String> sit = ch.body.get("sit");
        base.addAll(sit.subList(s.dy, sit.size()));
        List<char[]> rows = toRows(base);
        overlay(rows, ch.groom.lift, 0);
        if (!s.open) overlay(rows, ch.face.get("blink"), s.dy);

        int pr = s.paw[0], pc = s.paw[1];
        List<int[]> limb = new ArrayList<>(List.of(s.arm));
        Collections.addAll(limb, new int[]{pr, pc}, new int[]{pr, pc + 1}, new int[]{pr + 1, pc}, new int[]{pr + 1, pc + 1});
        for (int[] q : limb) {
            for (int[] d : SIDES) {
                int r = q[0] + d[0], c = q[1] + d[1];
                boolean onLimb = limb.stream().anyMatch(p -> p[0] == r && p[1] == c);
                if (!onLimb && r >= 0 && r < rows.size() && c >= 0 && c < ch.w && rows.get(r)[c] != '.') rows.get(r)[c] = 'o';
            }
        }
        for (int[] q : limb) rows.get(q[0])[q[1]] = q[0] == pr && (q[1] == pc || q[1] == pc + 1) ? 'q' : 'g';   // 발 윗줄만 밝게
        overlay(rows, s.ov, 0);
        return rows.stream().map(String::new).toList();
    }

    private static List<char[]> toRows(List<String> lines) {
        List<char[]> rows = new ArrayList<>();
        for (String line : lines) rows.add(line.toCharArray());
        return rows;
    }

    private static void overlay(List<char[]> rows, List<Px> list, int dy) {
        for (Px p : list) if (p.r + dy < rows.size()) rows.get(p.r + dy)[p.c] = p.v;
    }

    /** 무대 왼쪽 위를 원점으로 그린다. unit 은 한 칸의 화면 크기 */
    void paint(Graphics2D g0, double unit, double now, Font font) {
        Graphics2D g = (Graphics2D) g0.create();
        double sec = now / 1000;
        Picture pic = picture(sec);
        float base = active ? 1 : 0.55f;
        g.scale(unit, unit);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
        int ox = ch.ox, oy = STAGE_H - FLOOR;

        alpha(g, base);
        double half = Math.max(2, ch.w / 2.0 - 1 - air * 0.4);   // 높이 뛸수록 그림자가 작아진다
        fill(g, new Color(0, 0, 0, 90), ox + Math.round(sx) - half, oy, half * 2, 1);
        BufferedImage img = new BufferedImage(ch.gw, STAGE_H, BufferedImage.TYPE_INT_ARGB);
        pic.cells.forEach((k, color) -> {
            int x = ox + (int) (k >> 32), y = oy + k.intValue();
            if (x >= 0 && x < ch.gw && y >= 0 && y < STAGE_H) img.setRGB(x, y, color);
        });
        g.drawImage(img, 0, 0, null);

        if (sweat > 0) {   // 땀방울(Backspace)
            Color c = new Color(0x7cc7ff);
            double fall = (SWEAT_T - sweat) / SWEAT_T * 2.2;
            fill(g, c, ox + pic.headX + 4, oy + pic.headY + 1 + fall, 1, 1);
            fill(g, c, ox + pic.headX + 3.5, oy + pic.headY + 2 + fall, 2, 1);
        }
        for (double[] h : hearts) {
            alpha(g, (float) Math.min(1, h[4] / 0.6));
            for (int r = 0; r < HEART.length; r++) {
                for (int c = 0; c < HEART[r].length(); c++) {
                    if (HEART[r].charAt(c) == 'p') fill(g, new Color(0xf59ab0), ox + h[0] + c * 0.8, oy + h[1] + r * 0.8, 0.8, 0.8);
                }
            }
        }
        if (!active || seg != null && seg.f.equals("nap")) {   // Zzz
            g.setColor(new Color(0x9cdcfe));
            g.setFont(font.deriveFont(Font.BOLD, 4f));
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            for (int i = 0; i < 3; i++) {
                double p = (sec / 1.2 + i / 3.0) % 1;
                alpha(g, (float) (0.55 * (1 - p)));
                g.drawString(i == 2 ? "Z" : "z", (float) (ox + pic.headX + 5 + p * 4), (float) (oy + pic.headY - p * 8));
            }
        }
        g.dispose();
    }

    private static void alpha(Graphics2D g, float a) {
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, Math.max(0, a)));
    }

    private static void fill(Graphics2D g, Color c, double x, double y, double w, double h) {
        g.setColor(c);
        g.fill(new Rectangle2D.Double(x, y, w, h));
    }
}
