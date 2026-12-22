package dev.mcpfabric.client.handlers;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.mcpfabric.bridge.RpcException;
import dev.mcpfabric.bridge.RpcRouter;
import dev.mcpfabric.client.ClientMc;
import dev.mcpfabric.client.mixin.BossHealthOverlayAccessor;
import dev.mcpfabric.client.mixin.HudTextAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.BossHealthOverlay;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.numbers.NumberFormat;
import net.minecraft.network.chat.numbers.StyledFormat;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Read-only {@code hud.read}: what the server shows around the crosshair, as plain text. The sidebar
 * (same lines, order and limit as on screen), the boss bars, the action bar and the title. A part
 * that is not on screen is absent; {@code bossBars} is then an empty list.
 */
public final class HudHandlers {
	/** Vanilla draws at most 15 sidebar lines. */
	private static final int SIDEBAR_LINES = 15;
	/** Vanilla's sidebar order: highest score first, then the entry name. */
	private static final Comparator<PlayerScoreEntry> SIDEBAR_ORDER = Comparator.comparing(PlayerScoreEntry::value).reversed()
			.thenComparing(PlayerScoreEntry::owner, String.CASE_INSENSITIVE_ORDER);

	private HudHandlers() {}

	public static void register(RpcRouter router) {
		router.register("hud.read", ctx -> ClientMc.call(HudHandlers::read));
	}

	private static JsonObject read() throws RpcException {
		Minecraft mc = ClientMc.mc();
		JsonObject o = new JsonObject();

		Objective sidebar = sidebarObjective(ClientMc.level().getScoreboard(), ClientMc.player().getScoreboardName());
		if (sidebar != null) o.add("sidebar", sidebarJson(sidebar));

		JsonArray bars = new JsonArray();
		for (LerpingBossEvent bar : ((BossHealthOverlayAccessor) bossOverlay(mc)).mcpfabric$getEvents().values()) {
			JsonObject b = new JsonObject();
			b.addProperty("uuid", bar.getId().toString());
			b.addProperty("name", bar.getName().getString());
			b.addProperty("progress", bar.getProgress());
			b.addProperty("color", bar.getColor().name().toLowerCase(Locale.ROOT));
			b.addProperty("style", bar.getOverlay().name().toLowerCase(Locale.ROOT));
			bars.add(b);
		}
		o.add("bossBars", bars);

		HudTextAccessor text = hudText(mc);
		if (text.mcpfabric$getActionBarTime() > 0) {
			addPlain(o, "actionBar", text.mcpfabric$getActionBar());
			o.addProperty("actionBarTicks", text.mcpfabric$getActionBarTime());
		}
		// A subtitle is drawn only together with a title, but a server may send an empty title for it.
		if (text.mcpfabric$getTitleTime() > 0 && text.mcpfabric$getTitle() != null) {
			addPlain(o, "title", text.mcpfabric$getTitle());
			addPlain(o, "subtitle", text.mcpfabric$getSubtitle());
			o.addProperty("titleTicks", text.mcpfabric$getTitleTime());
		}
		return o;
	}

	private static Objective sidebarObjective(Scoreboard scoreboard, String player) {
		//? if >=26.2 {
		/*// A sidebar set for the player's team color replaces the common one, as on screen.
		PlayerTeam team = scoreboard.getPlayersTeam(player);
		if (team != null && team.getColor().isPresent()) {
			Objective own = scoreboard.getDisplayObjective(team.getColor().get().displaySlot());
			if (own != null) return own;
		}
		*///?}
		return scoreboard.getDisplayObjective(DisplaySlot.SIDEBAR);
	}

	private static JsonObject sidebarJson(Objective objective) {
		Scoreboard scoreboard = objective.getScoreboard();
		NumberFormat format = objective.numberFormatOrDefault(StyledFormat.SIDEBAR_DEFAULT);
		List<PlayerScoreEntry> entries = scoreboard.listPlayerScores(objective).stream()
				.filter(entry -> !entry.isHidden()).sorted(SIDEBAR_ORDER).limit(SIDEBAR_LINES).toList();
		JsonArray lines = new JsonArray();
		for (PlayerScoreEntry entry : entries) {
			JsonObject line = new JsonObject();
			line.addProperty("text", PlayerTeam.formatNameForTeam(scoreboard.getPlayersTeam(entry.owner()), entry.ownerName()).getString());
			line.addProperty("score", entry.value());
			line.addProperty("scoreText", entry.formatValue(format).getString());
			lines.add(line);
		}
		JsonObject o = new JsonObject();
		o.addProperty("objective", objective.getName());
		o.addProperty("title", objective.getDisplayName().getString());
		o.add("lines", lines);
		return o;
	}

	private static void addPlain(JsonObject o, String key, Component text) {
		if (text != null) o.addProperty(key, text.getString());
	}

	private static BossHealthOverlay bossOverlay(Minecraft mc) {
		//? if <26.2 {
		return mc.gui.getBossOverlay();
		//?} else
		/*return mc.gui.hud.getBossOverlay();*/
	}

	private static HudTextAccessor hudText(Minecraft mc) {
		//? if <26.2 {
		return (HudTextAccessor) mc.gui;
		//?} else
		/*return (HudTextAccessor) mc.gui.hud;*/
	}
}
