package io.ryoung.heatmap;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;

@ConfigGroup("heatmap")
public interface HeatmapConfig extends Config
{
	@ConfigSection(
		name = "Scale",
		description = "How item values map onto colors",
		position = 10
	)
	String scaleSection = "scale";

	@ConfigItem(
		keyName = "tutorial",
		name = "Show Heatmap Tutorial",
		description = "Show Heatmap Tutorial",
		position = 1
	)
	default boolean showTutorial()
	{
		return true;
	}

	@ConfigItem(
		keyName = "tutorial",
		name = "",
		description = ""
	)
	void setTutorial(boolean tutorial);

	@ConfigItem(
		keyName = "scaleType",
		name = "Scale",
		description = "Linear: color in proportion to value (the original behavior).<br>"
			+ "Logarithmic: every 10x jump in value moves the color by the same amount.<br>"
			+ "Rank: color by position in the tab, so the colors are always spread evenly.",
		position = 11,
		section = scaleSection
	)
	default ScaleType scaleType()
	{
		return ScaleType.LINEAR;
	}

	@ConfigItem(
		keyName = "scaleCeiling",
		name = "Top of scale",
		description = "Which value counts as fully red. Anything above it is also fully red.<br>"
			+ "Percentiles stop one or two very expensive items washing out everything else.",
		position = 12,
		section = scaleSection
	)
	default ScaleCeiling scaleCeiling()
	{
		return ScaleCeiling.HIGHEST;
	}

	@ConfigItem(
		keyName = "fixedCeiling",
		name = "Fixed top value",
		description = "Used when Top of scale is set to Fixed value.<br>"
			+ "A gp amount, with or without k, m or b: 250000, 100k, 2.5m, 1b",
		position = 13,
		section = scaleSection
	)
	default String fixedCeiling()
	{
		return "10m";
	}

	@ConfigItem(
		keyName = "ignoreCurrency",
		name = "Ignore coins and tokens",
		description = "Leave coins and platinum tokens out when working out the scale.<br>"
			+ "They are still colored.",
		position = 14,
		section = scaleSection
	)
	default boolean ignoreCurrency()
	{
		return false;
	}

	@ConfigItem(
		keyName = "ignoredItems",
		name = "Ignore items",
		description = "Comma-separated item names to leave out when working out the scale.<br>"
			+ "They are still colored. Use * as a wildcard, e.g. *bones",
		position = 15,
		section = scaleSection
	)
	default String ignoredItems()
	{
		return "";
	}
}
