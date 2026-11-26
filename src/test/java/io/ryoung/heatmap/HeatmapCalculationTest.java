package io.ryoung.heatmap;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import java.util.List;
import java.util.regex.Pattern;
import org.junit.Test;

public class HeatmapCalculationTest
{
	// --- fixed top value ---

	@Test
	public void parseGpReadsPlainAmountsAndShorthand()
	{
		assertEquals(250_000L, HeatmapCalculation.parseGp("250000"));
		assertEquals(10_000_000L, HeatmapCalculation.parseGp("10,000,000"));
		assertEquals(100_000L, HeatmapCalculation.parseGp("100k"));
		assertEquals(1_000_000L, HeatmapCalculation.parseGp("1m"));
		assertEquals(2_500_000L, HeatmapCalculation.parseGp("2.5M"));
		assertEquals(3_000_000_000L, HeatmapCalculation.parseGp("3b"));
	}

	@Test
	public void parseGpIgnoresSpacesAndGpSuffix()
	{
		assertEquals(250_000L, HeatmapCalculation.parseGp(" 250 k\n"));
		assertEquals(10_000_000L, HeatmapCalculation.parseGp("10m gp"));
	}

	@Test
	public void parseGpReturnsZeroWhenUnreadable()
	{
		assertEquals(0L, HeatmapCalculation.parseGp(null));
		assertEquals(0L, HeatmapCalculation.parseGp(""));
		assertEquals(0L, HeatmapCalculation.parseGp("lots"));
		assertEquals(0L, HeatmapCalculation.parseGp("-5k"));
	}

	@Test
	public void unreadableFixedTopFallsBackToHighestItem()
	{
		long top = HeatmapCalculation.parseGp("lots");
		assertEquals(50_000_000L, HeatmapScale.ceiling(new long[]{10, 250_000, 50_000_000}, ScaleCeiling.FIXED, top));
	}

	// --- ignore list ---

	@Test
	public void parsePatternsSplitsOnCommasAndNewLines()
	{
		assertTrue(HeatmapCalculation.parsePatterns("").isEmpty());
		assertTrue(HeatmapCalculation.parsePatterns(null).isEmpty());
		assertTrue(HeatmapCalculation.parsePatterns(" , \n ").isEmpty());
		assertEquals(3, HeatmapCalculation.parsePatterns(" Coins, *bones ,,\nTwisted bow ").size());
	}

	@Test
	public void ignoreListMatchesWholeNamesWithWildcardsIgnoringCase()
	{
		List<Pattern> p = HeatmapCalculation.parsePatterns("*bones, twisted bow, rune * (4)");
		assertTrue(HeatmapCalculation.matchesAny(p, "Dragon bones"));
		assertTrue(HeatmapCalculation.matchesAny(p, "Bones"));
		assertTrue(HeatmapCalculation.matchesAny(p, "Twisted bow"));
		assertTrue(HeatmapCalculation.matchesAny(p, "Rune pouch (4)"));
		assertFalse(HeatmapCalculation.matchesAny(p, "Bones to peaches"));
		assertFalse(HeatmapCalculation.matchesAny(p, "Twisted bow ornament kit"));
		assertFalse(HeatmapCalculation.matchesAny(p, null));
	}

	@Test
	public void ignoreListTreatsRegexCharactersAsText()
	{
		List<Pattern> p = HeatmapCalculation.parsePatterns("Prayer potion(4), .*");
		assertTrue(HeatmapCalculation.matchesAny(p, "Prayer potion(4)"));
		assertFalse(HeatmapCalculation.matchesAny(p, "Prayer potion4"));
		assertFalse(HeatmapCalculation.matchesAny(p, "Coal"));
	}
}
