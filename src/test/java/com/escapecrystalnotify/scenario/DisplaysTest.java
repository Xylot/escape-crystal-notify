package com.escapecrystalnotify.scenario;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig.ModelOverlayType;
import com.escapecrystalnotify.location.areas.AreaType;
import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.SortedSet;
import java.util.TreeSet;
import org.junit.Test;
import static org.junit.Assert.assertTrue;

/**
 * Where each crystal display draws, played through the plugin and drawn a frame at a time. Every display reads
 * steps 1 and 2 the same way, through its own on and "everywhere" switches, so each case sets every display's pair
 * alike: across the four pairs that covers each display's own four, as no display reads another's switches. The
 * places are one of each kind step 1 can make: warning, safe by the table, safe by the exclude list, warning only
 * with Display Everywhere, only an entrance, and none at all, and two where the crystal cannot teleport.
 */
public class DisplaysTest
{
	static final Color INVENTORY_ACTIVE = new Color(0x10, 0x20, 0x30);
	static final Color INVENTORY_INACTIVE = new Color(0x11, 0x21, 0x31);
	static final Color HIGHLIGHT_ACTIVE = new Color(0x12, 0x22, 0x32);
	static final Color HIGHLIGHT_INACTIVE = new Color(0x13, 0x23, 0x33);
	static final Color OUTLINE_ACTIVE = new Color(0x14, 0x24, 0x34);
	static final Color OUTLINE_INACTIVE = new Color(0x15, 0x25, 0x35);
	static final Color CIRCLE_ACTIVE = new Color(0x16, 0x26, 0x36);
	static final Color CIRCLE_INACTIVE = new Color(0x17, 0x27, 0x37);

	/** Every display's colours made visible and told apart, so a frame says which display drew in which state. */
	static Config visible(Config config)
	{
		return config.with("displays told apart by colour", c ->
		{
			put(c, "inventoryOverlayType", ModelOverlayType.BACKGROUND_FILL);
			put(c, "nonHardcoreInventoryOverlayType", ModelOverlayType.BACKGROUND_FILL);
			put(c, "inventoryActiveFillColor", INVENTORY_ACTIVE);
			put(c, "inventoryInactiveFillColor", INVENTORY_INACTIVE);
			put(c, "nonHardcoreInventoryActiveFillColor", HIGHLIGHT_ACTIVE);
			put(c, "nonHardcoreInventoryInactiveFillColor", HIGHLIGHT_INACTIVE);
			put(c, "playerOutlineActiveColor", OUTLINE_ACTIVE);
			put(c, "playerOutlineInactiveColor", OUTLINE_INACTIVE);
			put(c, "playerCircleActiveColor", CIRCLE_ACTIVE);
			put(c, "playerCircleInactiveColor", CIRCLE_INACTIVE);
		});
	}

	private static void put(Config c, String key, Object value)
	{
		c.others.put(key, Config.saved(value));
	}

	/** Every display's on and "everywhere" switches set alike. */
	static Config switches(Config config, boolean on, boolean everywhere)
	{
		return config.with("displays " + (on ? "on" : "off") + (everywhere ? ", everywhere" : ""), c ->
		{
			for (String key : List.of("enableInfoBox", "enableCrystal3d", "enablePlayerOutline", "enablePlayerCircle",
				"enableOnScreenWidget", "enableInventoryDisplay"))
			{
				put(c, key, on);
			}
			for (String key : List.of("alwaysDisplayInfoBox", "crystal3dDisplayEverywhere", "alwaysDisplayPlayerOutline",
				"alwaysDisplayPlayerCircle", "alwaysDisplayOnScreenWidget", "alwaysDisplayInventory"))
			{
				put(c, key, everywhere);
			}
		});
	}

	/** What one frame showed, in {@link Rules#displays}'s terms. */
	static SortedSet<String> observed(Map<String, String> frame)
	{
		SortedSet<String> shown = new TreeSet<>();
		if (frame.containsKey("InfoBox")) shown.add(Rules.INFO_BOX);
		if (frame.containsKey("Crystal3d")) shown.add(Rules.CRYSTAL_3D);
		if (frame.containsKey("ActiveCrystalOverlay")) shown.add(Rules.ACTIVE_WIDGET);
		if (frame.containsKey("InactiveCrystalOverlay")) shown.add(Rules.INACTIVE_WIDGET);
		if (frame.containsKey("TeleportDisabledPanel")) shown.add(Rules.TELEPORT_DISABLED_PANEL);
		String slot = frame.get("InventoryOverlay");
		if (slot != null)
		{
			if (slot.equals(hex(INVENTORY_ACTIVE))) shown.add(Rules.INVENTORY_ACTIVE);
			else if (slot.equals(hex(INVENTORY_INACTIVE))) shown.add(Rules.INVENTORY_INACTIVE);
			else if (slot.equals(hex(HIGHLIGHT_ACTIVE))) shown.add(Rules.HIGHLIGHT_ACTIVE);
			else if (slot.equals(hex(HIGHLIGHT_INACTIVE))) shown.add(Rules.HIGHLIGHT_INACTIVE);
			else shown.add("inventory in an unknown colour " + slot);
		}
		String player = frame.get("PlayerOutlineOverlay");
		if (player != null)
		{
			String lower = player.toLowerCase();
			if (lower.contains("outline #" + hex(OUTLINE_ACTIVE))) shown.add(Rules.OUTLINE_ACTIVE);
			if (lower.contains("outline #" + hex(OUTLINE_INACTIVE))) shown.add(Rules.OUTLINE_INACTIVE);
			if (lower.contains(hex(CIRCLE_ACTIVE))) shown.add(Rules.CIRCLE_ACTIVE);
			if (lower.contains(hex(CIRCLE_INACTIVE))) shown.add(Rules.CIRCLE_INACTIVE);
		}
		return shown;
	}

	static String hex(Color colour)
	{
		return String.format("%08x", colour.getRGB());
	}

	/** A place, and any settings it needs to be the kind of place it stands for. */
	static final class Spot
	{
		final String name;
		final Place place;
		final java.util.function.UnaryOperator<Config> settings;

		Spot(String name, Place place, java.util.function.UnaryOperator<Config> settings)
		{
			this.name = name;
			this.place = place;
			this.settings = settings;
		}

		@Override
		public String toString()
		{
			return name;
		}
	}

	static final List<Spot> SPOTS = List.of(
		new Spot("warning region", Places.CERBERUS, c -> c),
		new Spot("excluded region", Places.CERBERUS, c -> c.exclude(Places.CERBERUS)),
		new Spot("region the table makes safe", Places.FIGHT_CAVES, c -> c),
		new Spot("teleport-disabled warning region", Places.LUNAR_DREAMS, c -> c),
		new Spot("teleport-disabled region not warning", Places.LUNAR_DREAMS, c -> c.without(AreaType.DUNGEON).withoutTeleportDisabled()),
		new Spot("only an entrance", Places.WINTERTODT_DOOR, c -> c),
		new Spot("no area", Places.NOWHERE, c -> c),
		new Spot("no area, Display Everywhere on", Places.NOWHERE, Config::everywhere));

	static final List<Crystal> CRYSTALS = List.of(Crystal.ACTIVE, Crystal.INACTIVE, Crystal.EQUIPPED, Crystal.MISSING, Crystal.STORED);

	static final class Case
	{
		final Spot spot;
		final Player player;
		final Config config;

		Case(Spot spot, Player player, Config config)
		{
			this.spot = spot;
			this.player = player;
			this.config = config;
		}

		@Override
		public String toString()
		{
			return spot + " for " + player + " | " + config;
		}
	}

	static List<Case> cases()
	{
		List<Case> cases = new ArrayList<>();
		for (Spot spot : SPOTS)
		for (Account account : List.of(Account.HARDCORE, Account.REGULAR))
		for (boolean hardcoreOnly : new boolean[]{true, false})
		{
			if (account.isHardcore() && !hardcoreOnly) continue;
			for (Crystal crystal : CRYSTALS)
			for (boolean on : new boolean[]{true, false})
			for (boolean everywhere : new boolean[]{true, false})
			for (boolean onlyInactive : new boolean[]{true, false})
			for (boolean highlight : new boolean[]{true, false})
			{
				Config config = spot.settings.apply(hardcoreOnly ? Config.DEFAULTS : Config.DEFAULTS.allowNonHardcore());
				config = switches(visible(config), on, everywhere)
					.set("onlyDisplayInactiveOnScreenWidget", onlyInactive)
					.set("enableNonHardcoreInventoryHighlight", highlight);
				cases.add(new Case(spot, Player.of(account).with(crystal).with(Player.Diary.NO_ELITE), config));
			}
		}
		return cases;
	}

	@Test
	public void eachDisplayShowsWhereItsSwitchesAndThePlaceSay() throws Exception
	{
		List<String> failures = Parallel.run(cases(), each ->
		{
			try (Game game = Game.start(each.player, each.config))
			{
				game.loginAt(each.spot.place).ticks(2);
				SortedSet<String> actual = observed(game.displays());
				SortedSet<String> expected = Rules.displays(each.spot.place, each.player, each.config);
				return actual.equals(expected) ? List.of() : List.of(each + ": expected " + expected + ", got " + actual);
			}
		});
		assertTrue(failures.size() + " differ:\n" + String.join("\n", failures.subList(0, Math.min(40, failures.size()))),
			failures.isEmpty());
	}
}
