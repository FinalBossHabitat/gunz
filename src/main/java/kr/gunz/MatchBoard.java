package kr.gunz;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.*;

final class MatchBoard {
    private final Scoreboard board=Bukkit.getScoreboardManager().getNewScoreboard();
    private final Team red,blue;
    private final Objective hp,kills;
    MatchBoard(boolean boss) {
        red=team("red",boss?"보스":"RED",boss?NamedTextColor.LIGHT_PURPLE:NamedTextColor.RED);
        blue=team("blue",boss?"헌터":"BLUE",NamedTextColor.AQUA);
        hp=board.registerNewObjective("gz_hp",Criteria.DUMMY,Component.text("♥",NamedTextColor.RED));
        hp.setDisplaySlot(DisplaySlot.BELOW_NAME);
        kills=board.registerNewObjective("gz_kills",Criteria.DUMMY,Component.text("처치"));
        kills.setDisplaySlot(DisplaySlot.PLAYER_LIST);
    }
    private Team team(String key,String name,NamedTextColor color) {
        Team t=board.registerNewTeam(key);
        t.color(color);t.prefix(Component.text("["+name+"] ",color));
        t.setOption(Team.Option.COLLISION_RULE,Team.OptionStatus.NEVER);
        return t;
    }
    void enter(Player p,boolean isRed) {
        (isRed?red:blue).addEntry(p.getName());
        p.setScoreboard(board);
        update(p,0,false);
    }
    void update(Player p,int score,boolean dead) {
        hp.getScore(p.getName()).setScore(dead?0:(int)Math.ceil(p.getHealth()));
        kills.getScore(p.getName()).setScore(score);
    }
    void leave(Player p,Scoreboard previous) {
        red.removeEntry(p.getName());blue.removeEntry(p.getName());
        board.resetScores(p.getName());
        if (p.getScoreboard()==board) p.setScoreboard(previous);
    }
}
