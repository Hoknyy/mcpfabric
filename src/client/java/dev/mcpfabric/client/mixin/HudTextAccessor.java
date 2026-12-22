package dev.mcpfabric.client.mixin;

//? if <26.2 {
import net.minecraft.client.gui.Gui;
//?} else
/*import net.minecraft.client.gui.Hud;*/
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Read access to the title, subtitle and action bar. They moved from {@code Gui} to {@code Hud} in 26.2. */
//? if <26.2 {
@Mixin(Gui.class)
//?} else
/*@Mixin(Hud.class)*/
public interface HudTextAccessor {
	@Accessor("title")
	@Nullable Component mcpfabric$getTitle();

	@Accessor("subtitle")
	@Nullable Component mcpfabric$getSubtitle();

	@Accessor("titleTime")
	int mcpfabric$getTitleTime();

	@Accessor("overlayMessageString")
	@Nullable Component mcpfabric$getActionBar();

	@Accessor("overlayMessageTime")
	int mcpfabric$getActionBarTime();
}
