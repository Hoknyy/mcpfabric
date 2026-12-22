package dev.mcpfabric.client;

import dev.mcpfabric.McpFabric;
import dev.mcpfabric.bridge.MainThread;
import dev.mcpfabric.bridge.RpcException;
import dev.mcpfabric.bridge.ThrowingSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;

/** Null-safe access to client singletons + scheduling onto the render thread. */
public final class ClientMc {
	private ClientMc() {}

	public static Minecraft mc() {
		return Minecraft.getInstance();
	}

	public static LocalPlayer player() throws RpcException {
		LocalPlayer p = mc().player;
		if (p == null) throw RpcException.noClientPlayer();
		return p;
	}

	public static ClientLevel level() throws RpcException {
		ClientLevel l = mc().level;
		if (l == null) throw RpcException.noClientPlayer();
		return l;
	}

	public static MultiPlayerGameMode gameMode() throws RpcException {
		MultiPlayerGameMode g = mc().gameMode;
		if (g == null) throw RpcException.noClientPlayer();
		return g;
	}

	/**
	 * Turn the player like a mouse does: yaw keeps counting past 180 and takes the shorter way round.
	 * Jumping from 179 to -179 is a 358 degree turn to the server, which anticheats flag.
	 */
	public static void turn(LocalPlayer p, float yaw, float pitch) {
		float continuous = p.getYRot() + Mth.wrapDegrees(yaw - p.getYRot());
		p.setYRot(continuous);
		p.setXRot(Mth.clamp(pitch, -90.0F, 90.0F));
		p.setYHeadRot(continuous);
		p.setYBodyRot(continuous);
	}

	/** Run a task on the render thread and wait for the result. */
	public static <T> T call(ThrowingSupplier<T> task) throws RpcException {
		return MainThread.call(mc(), McpFabric.config().callTimeoutMs, () -> {
			BotController.get().synchronizeLifecycle(mc());
			dev.mcpfabric.bridge.RpcExecution.check();
			return task.get();
		});
	}
}
