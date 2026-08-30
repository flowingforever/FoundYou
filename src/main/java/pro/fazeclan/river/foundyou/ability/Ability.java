package pro.fazeclan.river.foundyou.ability;

import lombok.Getter;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;
import pro.fazeclan.river.foundyou.FoundYou;
import pro.fazeclan.river.foundyou.event.GameAddPlayerEvent;
import pro.fazeclan.river.foundyou.role.Faction;
import pro.fazeclan.river.foundyou.util.RoleUtil;
import pro.fazeclan.river.jarona.condition.*;

import java.io.File;
import java.util.function.Function;

@SuppressWarnings("unchecked")
public class Ability implements Listener {

    @Getter
    private final String id;
    @Getter
    private final ItemStack display;

    private final File file;
    private final YamlConfiguration config;

    public Ability(String id, ItemStack display) {
        var plugin = FoundYou.getInstance();

        plugin.saveResource("abilities/" + id + ".yml", false);
        this.file = new File(plugin.getDataFolder(), "abilities/" + id + ".yml");
        this.config = YamlConfiguration.loadConfiguration(this.file);

        this.id = id;
        this.display = display;
    }

    public <T> T getDefaultAbilityProperty(String key, T def) {
        return (T) config.get(key, def);
    }

    public boolean hasAbility(Player player) {
        var role = RoleUtil.getRole(player);
        if (role == null) return false;
        return role.getAbilities().contains(getId());
    }

    public String buildUses(int max, int used) {
        var sb = new StringBuilder();
        for (int i = 0; i < max; i++) {
            if (i < max - used) {
                sb.append("<green>■</green>").append(" ");
            } else {
                sb.append("<red>■</red>").append(" ");
            }
        }
        return sb.toString().trim();
    }

    public void initializeAbilityCondition(GameAddPlayerEvent event, ConditionManager manager, Function<Condition, String> hud) {
        var player = event.getPlayer();
        var condition = manager.getPlayerConditions(player)
                .getOrCreate(
                        getId() + "_ability",
                        new TimedCondition(
                                TimedCondition.Type.GAME_TICK,
                                c -> null,
                                player.getUniqueId()
                        )
                );

        condition.reset();
        condition.setHud(hud);
        condition.setHudCondition((_, _) -> true);
        condition.setPriority(200);
    }

    public void initializeAbilitySwitchCondition(GameAddPlayerEvent event, ConditionManager manager, Function<Condition, String> hud) {
        var player = event.getPlayer();
        var condition = manager.getPlayerConditions(player)
                .getOrCreate(
                        getId() + "_ability",
                        new SwitchCondition(
                                true,
                                hud,
                                player.getUniqueId()
                        )
                );

        condition.reset();
        condition.setHud(hud);
        condition.setHudCondition((_, _) -> true);
        condition.setPriority(200);
    }

    public void initializeAbilityUsesCondition(GameAddPlayerEvent event, int maxUses, ConditionManager manager, Function<Condition, String> hud) {
        var player = event.getPlayer();
        var condition = manager.getPlayerConditions(player)
                .getOrCreate(
                        getId() + "_ability",
                        new TimedUseCondition(
                                TimedCondition.Type.GAME_TICK,
                                _ -> null,
                                player.getUniqueId(),
                                maxUses
                        )
                );

        condition.reset();
        condition.setHud(hud);
        condition.setHudCondition((_, _) -> true);
        condition.setPriority(200);
    }

    public boolean isRunner(Player player) {
        var role = RoleUtil.getRole(player);
        if (role == null) return false;
        return Faction.RUNNERS.equals(role.getFaction());
    }

    public boolean isHunter(Player player) {
        var role = RoleUtil.getRole(player);
        if (role == null) return false;
        return Faction.HUNTERS.equals(role.getFaction());
    }
}
