package de.testo.mods;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

public class PackMixerClient implements ClientModInitializer {
	public static final String MOD_ID = "testo_mods";
	/** Testo Mods: only the features of the Mods area (no texture packs, cosmetics menu, phone, trailer). Updates: own GitHub page. */
	public static final boolean MODS_ONLY = true;
	public static final ModLog LOGGER = new ModLog();
	public static final String CREDIT = "Made by Testo";

	private static KeyMapping openKey;

	public static KeyMapping openKey() {
		return openKey;
	}

	@Override
	public void onInitializeClient() {
		InvSee.register();
		PackMixerConfig.ensureDirs();
		PackMixerConfig.loadCategories(); // writes categories.json on first start
		DurabilityGuard.register();
		DropProtection.register();
		HitEffects.register();
		ClientTickEvents.START_CLIENT_TICK.register(DropProtection::tick);

		KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MOD_ID, "main"));
		openKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.testomods.open", InputConstants.Type.KEYSYM, InputConstants.KEY_K, category));
		Features.zoomKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.testomods.zoom", InputConstants.Type.KEYSYM, InputConstants.KEY_C, category));
		de.testo.mods.phone.mc.PhoneClient.init(); // Testo Handy: contacts, messages, photos, FaceTime
		ClientLifecycleEvents.CLIENT_STARTED.register(client -> Updater.checkAsync()); // only if Auto-Update is on
		ClientLifecycleEvents.CLIENT_STARTED.register(client -> {
			// the mod's own small pack (Ancient Debris, Cobweb, Studio): quick reloads, rebuilt after an update
			QuickReload.started(client.getResourcePackDirectory().resolve(PackMixerConfig.OUTPUT_PACK_NAME));
			PackBuilder.rebuildAfterUpdate();
		});

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			PreviewCache.pump(6_000_000L); // finished menu pictures, at most 6 ms per tick
			JpgTexture.tick(client);
			HitEffects.tick(client);
			Features.tick(client);
			Sight.tick(client);
			AutoTest.tick(client);
			CrystalSound.tick(client);
			CrystalAnim.tick(client);
			HitCrosshair.tick(client);
			QuickReload.tick(client);
			CosmeticSync.tick(client); // only to know who else uses Testo (Badges) – no cosmetics in Testo Mods
			Updater.tick(client);
			while (openKey.consumeClick()) {
				if (client.gui.screen() == null) {
					client.gui.setScreen(new HubScreen(null));
				}
			}
		});
	}
}
