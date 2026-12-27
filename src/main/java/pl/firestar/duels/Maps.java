package pl.firestar.duels;

import org.bukkit.*;
import org.bukkit.block.data.type.Leaves;
import java.util.Random;

/** Budowanie domyslnych aren (arena1-8, sumo1-3, nemos1-6, end1-4). */
class Maps {
    final Duels pl;
    final World w, end;
    final Random r = new Random(7);

    Maps(Duels pl, World w, World end) { this.pl = pl; this.w = w; this.end = end; }

    void set(World world, int x, int y, int z, Material m) { world.getBlockAt(x, y, z).setType(m, false); }

    void clear(int cx, int cz, int rad, int y1, int y2) {
        for (int x = -rad; x <= rad; x++)
            for (int z = -rad; z <= rad; z++)
                for (int y = y1; y <= y2; y++)
                    if (!w.getBlockAt(cx + x, y, cz + z).getType().isAir()) set(w, cx + x, y, cz + z, Material.AIR);
    }

    /** Spod wyspy w ksztalcie stozka. */
    void under(World world, int cx, int cz, int rad, int top, Material a, Material b) {
        for (int x = -rad; x <= rad; x++)
            for (int z = -rad; z <= rad; z++) {
                double d = Math.sqrt(x * x + z * z) / rad;
                if (d > 1) continue;
                int depth = 2 + (int) ((1 - d * d) * rad * .45) + r.nextInt(3);
                for (int y = 1; y <= depth; y++) set(world, cx + x, top - y, cz + z, r.nextInt(4) == 0 ? b : a);
            }
    }

    void tree(int x, int y, int z, Material log, Material leaves) {
        for (int i = 0; i < 6; i++) set(w, x, y + i, z, log);
        for (int dx = -3; dx <= 3; dx++)
            for (int dy = -2; dy <= 2; dy++)
                for (int dz = -3; dz <= 3; dz++)
                    if (dx * dx + dy * dy * 2 + dz * dz <= 10 && w.getBlockAt(x + dx, y + 6 + dy, z + dz).getType().isAir()) {
                        Leaves l = (Leaves) leaves.createBlockData();
                        l.setPersistent(true);
                        w.getBlockAt(x + dx, y + 6 + dy, z + dz).setBlockData(l, false);
                    }
    }

    void build() {
        // podloga, akcent, filar, liscie, pien
        Material[][] t = {
                {Material.GRASS_BLOCK, Material.STONE_BRICKS, Material.CHISELED_STONE_BRICKS, Material.OAK_LEAVES, Material.OAK_LOG},
                {Material.SAND, Material.SMOOTH_SANDSTONE, Material.CHISELED_SANDSTONE, Material.ACACIA_LEAVES, Material.ACACIA_LOG},
                {Material.SNOW_BLOCK, Material.PACKED_ICE, Material.BLUE_ICE, Material.SPRUCE_LEAVES, Material.SPRUCE_LOG},
                {Material.SMOOTH_QUARTZ, Material.RED_CONCRETE, Material.BLACK_CONCRETE, Material.CHERRY_LEAVES, Material.CHERRY_LOG},
                {Material.PODZOL, Material.DARK_OAK_PLANKS, Material.STRIPPED_DARK_OAK_LOG, Material.DARK_OAK_LEAVES, Material.DARK_OAK_LOG},
                {Material.WHITE_CONCRETE, Material.BLACK_CONCRETE, Material.GOLD_BLOCK, Material.AZALEA_LEAVES, Material.OAK_LOG},
                {Material.NETHERRACK, Material.POLISHED_BLACKSTONE_BRICKS, Material.GILDED_BLACKSTONE, Material.MANGROVE_LEAVES, Material.CRIMSON_STEM},
                {Material.MOSS_BLOCK, Material.MOSSY_STONE_BRICKS, Material.MOSSY_COBBLESTONE, Material.FLOWERING_AZALEA_LEAVES, Material.OAK_LOG}};
        for (int n = 0; n < t.length; n++) {
            int cx = n * 200;
            clear(cx, 0, 28, 80, 130);
            under(w, cx, 0, 30, 100, Material.STONE, Material.ANDESITE);
            for (int x = -27; x <= 27; x++)
                for (int z = -27; z <= 27; z++) {
                    int m = Math.max(Math.abs(x), Math.abs(z));
                    double d = Math.sqrt(x * x + z * z);
                    Material b = t[n][0];
                    if (m >= 19 && m <= 21 || d > 8 && d <= 9.3 || x == 0 && m < 19) b = t[n][1];
                    if (d <= 3) b = (x + z) % 2 == 0 ? t[n][2] : t[n][1];
                    if (m > 21 && d > 30) continue;
                    set(w, cx + x, 100, z, b);
                    if (m > 21) set(w, cx + x, 99, z, t[n][1]);
                    if (m == 21) {
                        boolean post = (x + z) % 7 == 0;
                        for (int y = 101; y <= 103; y++) set(w, cx + x, y, z, post ? t[n][2] : y == 101 ? t[n][1] : Material.BARRIER);
                        if (post) set(w, cx + x, 104, z, Material.SEA_LANTERN);
                        for (int y = post ? 105 : 104; y <= 118; y++) set(w, cx + x, y, z, Material.BARRIER);
                    }
                }
            for (int sx = -1; sx <= 1; sx += 2)
                for (int sz = -1; sz <= 1; sz += 2) {
                    tree(cx + sx * 24, 101, sz * 24, t[n][4], t[n][3]);
                    for (int y = 101; y <= 110; y++) set(w, cx + sx * 21, y, sz * 21, t[n][2]);
                    set(w, cx + sx * 21, 111, sz * 21, Material.SHROOMLIGHT);
                }
            for (int i = -14; i <= 14; i += 14) {
                tree(cx + i, 101, 25, t[n][4], t[n][3]);
                tree(cx + i, 101, -25, t[n][4], t[n][3]);
            }
            save("arena" + (n + 1), w, "zwykla", cx, 0, 14, 20, 96, 130);
        }
        for (int n = 0; n < 3; n++) {
            int cx = n * 200;
            clear(cx, 300, 12, 85, 118);
            under(w, cx, 300, 7, 100, Material.DEEPSLATE, Material.TUFF);
            for (int x = -7; x <= 7; x++)
                for (int z = -7; z <= 7; z++) {
                    double d = Math.sqrt(x * x + z * z);
                    if (d <= 7) set(w, cx + x, 100, 300 + z, d > 6 ? Material.RED_CONCRETE : d < 1.5 ? Material.GOLD_BLOCK : d > 3 && d < 4 ? Material.BLACK_CONCRETE : Material.SMOOTH_QUARTZ);
                }
            save("sumo" + (n + 1), w, "sumo", cx, 300, 4, 20, 96, 120);
        }
        for (int n = 0; n < 6; n++) {
            int cx = n * 100;
            clear(cx, 600, 9, 96, 116);
            for (int x = -6; x <= 6; x++)
                for (int z = -6; z <= 6; z++) {
                    set(w, cx + x, 100, 600 + z, Material.BEDROCK);
                    if (Math.abs(x) == 6 || Math.abs(z) == 6) {
                        for (int y = 101; y <= 105; y++) set(w, cx + x, y, 600 + z, Material.BEDROCK);
                        if (Math.abs(x) == Math.abs(z)) set(w, cx + x, 106, 600 + z, Material.SEA_LANTERN);
                    }
                }
            save("nemos" + (n + 1), w, "nemos", cx, 600, 4, 8, 98, 114);
        }
        for (int n = 0; n < 4; n++) {
            int cx = 1000 + n * 300;
            under(end, cx, 0, 32, 100, Material.END_STONE, Material.END_STONE);
            for (int x = -32; x <= 32; x++)
                for (int z = -32; z <= 32; z++) {
                    double d = Math.sqrt(x * x + z * z);
                    if (d > 32) continue;
                    set(end, cx + x, 100, z, d > 30 || d > 11 && d <= 12.3 ? Material.PURPUR_BLOCK : d < 3 ? Material.CRYING_OBSIDIAN
                            : r.nextInt(9) == 0 ? Material.END_STONE_BRICKS : Material.END_STONE);
                }
            for (int i = 0; i < 6; i++) {
                double a = Math.PI / 6 + i * Math.PI / 3 + Math.PI / 6;
                int px = cx + (int) Math.round(25 * Math.cos(a)), pz = (int) Math.round(25 * Math.sin(a));
                int h = 14 + (i % 3) * 5;
                for (int x = -2; x <= 2; x++)
                    for (int z = -2; z <= 2; z++)
                        if (x * x + z * z <= 5) for (int y = 101; y <= 100 + h; y++) set(end, px + x, y, pz + z, Material.OBSIDIAN);
                set(end, px, 101 + h, pz, Material.BEDROCK);
                set(end, px, 102 + h, pz, Material.SEA_LANTERN);
            }
            save("end" + (n + 1), end, "end", cx, 0, 18, 45, 80, 170);
        }
        pl.save(pl.arenas, "arenas.yml");
    }

    void save(String name, World world, String type, int cx, int cz, int off, int rad, int y1, int y2) {
        String p = "areny." + name;
        pl.arenas.set(p + ".wlaczona", true);
        pl.arenas.set(p + ".typ", type);
        pl.arenas.set(p + ".sumo", type.equals("sumo"));
        pl.arenas.set(p + ".pos1", new Location(world, cx - off + .5, 101, cz + .5, -90, 0));
        pl.arenas.set(p + ".pos2", new Location(world, cx + off + .5, 101, cz + .5, 90, 0));
        pl.arenas.set(p + ".rog1", new Location(world, cx - rad, y1, cz - rad));
        pl.arenas.set(p + ".rog2", new Location(world, cx + rad, y2, cz + rad));
    }
}
