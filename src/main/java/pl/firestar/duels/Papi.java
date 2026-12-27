package pl.firestar.duels;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;

/** %fsduels_elo%, _ranga, _wygrane, _przegrane, _streak, _best, _elo_<kit> */
class Papi extends PlaceholderExpansion {
    final Duels pl;
    Papi(Duels pl) { this.pl = pl; }
    @Override public String getIdentifier() { return "fsduels"; }
    @Override public String getAuthor() { return "FIRESTAR"; }
    @Override public String getVersion() { return "1.0"; }
    @Override public boolean persist() { return true; }

    @Override
    public String onRequest(OfflinePlayer p, String key) {
        if (p == null) return "";
        var u = p.getUniqueId();
        if (key.startsWith("elo_")) return String.valueOf(pl.elo(u, key.substring(4)));
        return switch (key) {
            case "elo" -> String.valueOf(pl.elo(u));
            case "ranga" -> pl.rank(pl.elo(u));
            case "wygrane", "przegrane", "streak", "best" -> String.valueOf(pl.stat(u, key));
            default -> null;
        };
    }
}
