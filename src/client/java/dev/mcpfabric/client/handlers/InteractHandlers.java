package dev.mcpfabric.client.handlers;

import com.google.gson.JsonObject;
import dev.mcpfabric.McpFabric;
import dev.mcpfabric.bridge.Json;
import dev.mcpfabric.bridge.RpcException;
import dev.mcpfabric.bridge.RpcRouter;
import dev.mcpfabric.client.BotController;
import dev.mcpfabric.client.ClientMc;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Locale;
import java.util.UUID;

/** Interaction: break/place blocks, use items, attack/use entities, drop held item. */
public final class InteractHandlers {
	private InteractHandlers() {}

	public static void register(RpcRouter router) {
		router.register("interact.breakBlock", ctx -> ClientMc.call(() -> {
			requireControl();
			MultiPlayerGameMode gm = ClientMc.gameMode();
			LocalPlayer p = ClientMc.player();
			BlockPos pos = BlockPos.containing(ctx.getDouble("x"), ctx.getDouble("y"), ctx.getDouble("z"));
			Direction face = faceToward(pos, p.getEyePosition());
			String mode = ctx.optString("mode", "survival");
			JsonObject o = new JsonObject();
			if ("instant".equals(mode)) {
				boolean broke = gm.destroyBlock(pos);
				p.swing(InteractionHand.MAIN_HAND);
				o.addProperty("broke", broke);
				o.addProperty("mode", "instant");
			} else {
				gm.startDestroyBlock(pos, face);
				BotController.get().startMining(pos, face);
				p.swing(InteractionHand.MAIN_HAND);
				o.addProperty("started", true);
				o.addProperty("mode", "survival");
				o.addProperty("note", "Mining continues each tick; poll get_block to confirm it broke.");
			}
			return o;
		}));

		router.register("interact.placeBlock", ctx -> ClientMc.call(() -> {
			requireControl();
			MultiPlayerGameMode gm = ClientMc.gameMode();
			LocalPlayer p = ClientMc.player();
			BlockPos pos = BlockPos.containing(ctx.getDouble("x"), ctx.getDouble("y"), ctx.getDouble("z"));
			Direction face = parseFace(ctx.optString("face", "up"));
			Vec3 hitLoc = new Vec3(
					pos.getX() + 0.5 + face.getStepX() * 0.5,
					pos.getY() + 0.5 + face.getStepY() * 0.5,
					pos.getZ() + 0.5 + face.getStepZ() * 0.5);
			BlockHitResult hit = new BlockHitResult(hitLoc, face, pos, false);
			InteractionResult result = gm.useItemOn(p, InteractionHand.MAIN_HAND, hit);
			p.swing(InteractionHand.MAIN_HAND);
			JsonObject o = new JsonObject();
			o.addProperty("result", String.valueOf(result));
			return o;
		}));

		router.register("interact.useItem", ctx -> {
			ClientMc.call(() -> {
				requireControl();
				return ClientMc.player();
			});
			// Right after a look, the crosshair and the server can both still have the old aim.
			awaitRotation();
			return ClientMc.call(() -> {
				requireControl();
				MultiPlayerGameMode gm = ClientMc.gameMode();
				LocalPlayer p = ClientMc.player();
				HitResult crosshair = ClientMc.mc().hitResult;
				// Like a vanilla right-click: the entity or block under the crosshair first, the item on its own last.
				if (crosshair instanceof EntityHitResult hit && canReach(p, hit.getEntity())) {
					InteractionResult result = interact(gm, p, hit.getEntity(), hit);
					if (result.consumesAction()) return useResult("entity", result);
				} else if (crosshair instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
					InteractionResult result = gm.useItemOn(p, InteractionHand.MAIN_HAND, hit);
					if (result.consumesAction()) p.swing(InteractionHand.MAIN_HAND);
					if (result.consumesAction() || InteractionResult.FAIL.equals(result)) return useResult("block", result);
				}
				return useResult("air", gm.useItem(p, InteractionHand.MAIN_HAND));
			});
		});

		router.register("interact.attackEntity", ctx -> ClientMc.call(() -> {
			requireControl();
			MultiPlayerGameMode gm = ClientMc.gameMode();
			LocalPlayer p = ClientMc.player();
			Entity e = findEntity(ctx.getString("uuid"));
			gm.attack(p, e);
			p.swing(InteractionHand.MAIN_HAND);
			return Json.ok("attacked " + e.getName().getString());
		}));

		router.register("interact.useEntity", ctx -> {
			String uuid = ctx.getString("uuid");
			// Click it like a player does: look at the middle of the entity, then right-click the spot the
			// look ray meets. Plugin NPCs and armor stands act on that positioned click.
			ClientMc.call(() -> {
				requireControl();
				LocalPlayer p = ClientMc.player();
				Entity e = findEntity(uuid);
				lookHitInReach(p, e); // Neither turn for an entity out of reach nor click it.
				lookAt(p, e.getBoundingBox().getCenter());
				return null;
			});
			awaitRotation();
			return ClientMc.call(() -> {
				requireControl();
				LocalPlayer p = ClientMc.player();
				Entity e = findEntity(uuid);
				// Taken now, not when aiming: the entity may have moved while the rotation was sent.
				return useResult("entity", interact(ClientMc.gameMode(), p, e, new EntityHitResult(e, lookHitInReach(p, e))));
			});
		});

		router.register("interact.dropItem", ctx -> ClientMc.call(() -> {
			LocalPlayer p = ClientMc.player();
			boolean whole = ctx.optBool("wholeStack", false);
			p.drop(whole);
			return Json.ok(whole ? "dropped stack" : "dropped one");
		}));
	}

	private static JsonObject useResult(String target, InteractionResult result) {
		JsonObject o = new JsonObject();
		o.addProperty("target", target);
		o.addProperty("result", String.valueOf(result));
		return o;
	}

	/** Entity right-click. Before 26.1 vanilla tried the precise hit position first. */
	private static InteractionResult interact(MultiPlayerGameMode gm, LocalPlayer p, Entity e, EntityHitResult hit) {
		//? if <26.1 {
		InteractionResult at = gm.interactAt(p, e, hit, InteractionHand.MAIN_HAND);
		return at.consumesAction() ? at : gm.interact(p, e, InteractionHand.MAIN_HAND);
		//?} else
		/*return gm.interact(p, e, hit, InteractionHand.MAIN_HAND);*/
	}

	private static boolean canReach(LocalPlayer p, Entity e) {
		//? if <1.21.11 {
		return p.canInteractWithEntity(e, 0.0);
		//?} else
		/*return p.isWithinEntityInteractionRange(e, 0.0);*/
	}

	private static void lookAt(LocalPlayer p, Vec3 target) {
		Vec3 d = target.subtract(p.getEyePosition());
		float yaw = (float) (Mth.atan2(d.z, d.x) * (180.0 / Math.PI)) - 90.0F;
		float pitch = (float) (-(Mth.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * (180.0 / Math.PI)));
		ClientMc.turn(p, yaw, pitch);
	}

	/**
	 * Where a look at the middle of the entity meets it: the first point of its pick box on the ray
	 * from the eye, or the eye itself when it is inside that box, as vanilla's crosshair pick does.
	 */
	private static Vec3 lookHit(LocalPlayer p, Entity e) {
		Vec3 eye = p.getEyePosition();
		AABB box = e.getBoundingBox().inflate(e.getPickRadius());
		if (box.contains(eye)) return eye;
		Vec3 center = box.getCenter();
		return box.clip(eye, eye.add(center.subtract(eye).scale(2.0))).orElse(center);
	}

	/**
	 * {@link #lookHit}, refused beyond the range a player's own crosshair has. The vanilla server accepts
	 * three more blocks as lag margin, but no real client clicks there and anticheats reject it.
	 */
	private static Vec3 lookHitInReach(LocalPlayer p, Entity e) throws RpcException {
		Vec3 hit = lookHit(p, e);
		double distance = p.getEyePosition().distanceTo(hit);
		double range = p.entityInteractionRange();
		if (distance > range) {
			throw RpcException.badRequest(String.format(Locale.ROOT,
					"The entity is %.1f blocks away, beyond the interaction range (%.1f); move closer first.", distance, range));
		}
		return hit;
	}

	/**
	 * The use packets carry no rotation: the server judges them by the last one it got, which the
	 * client sends with its next tick. Wait two ticks, off the render thread.
	 */
	private static void awaitRotation() throws RpcException {
		try {
			Thread.sleep(100);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new RpcException("interrupted", "Interrupted before the click; nothing was clicked.");
		}
	}

	private static void requireControl() throws RpcException {
		if (!McpFabric.config().enablePlayerControl) {
			throw RpcException.unavailable("Player control is disabled in mcpfabric.config.json (enablePlayerControl=false).");
		}
	}

	private static Entity findEntity(String uuidStr) throws RpcException {
		UUID uuid;
		try {
			uuid = UUID.fromString(uuidStr);
		} catch (IllegalArgumentException e) {
			throw RpcException.badRequest("Invalid UUID: " + uuidStr);
		}
		for (Entity e : ClientMc.level().entitiesForRendering()) {
			if (e.getUUID().equals(uuid)) return e;
		}
		throw RpcException.notFound("No visible entity with uuid " + uuid);
	}

	private static Direction parseFace(String name) {
		Direction d = Direction.byName(name.toLowerCase());
		return d == null ? Direction.UP : d;
	}

	private static Direction faceToward(BlockPos pos, Vec3 eye) {
		double dx = eye.x - (pos.getX() + 0.5);
		double dy = eye.y - (pos.getY() + 0.5);
		double dz = eye.z - (pos.getZ() + 0.5);
		double ax = Math.abs(dx), ay = Math.abs(dy), az = Math.abs(dz);
		if (ax >= ay && ax >= az) return dx > 0 ? Direction.EAST : Direction.WEST;
		if (az >= ax && az >= ay) return dz > 0 ? Direction.SOUTH : Direction.NORTH;
		return dy > 0 ? Direction.UP : Direction.DOWN;
	}
}
