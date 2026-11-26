package io.ryoung.heatmap;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import java.util.Arrays;
import org.junit.Test;

public class HeatmapScaleTest
{
	private static final float EPS = 1e-4f;

	private static HeatmapScale scale(ScaleType type, ScaleCeiling ceiling, long fixed, long... values)
	{
		return HeatmapScale.build(values, type, ceiling, fixed);
	}

	private static HeatmapScale linear(long... values)
	{
		return scale(ScaleType.LINEAR, ScaleCeiling.HIGHEST, 0, values);
	}

	/** The original formula: (x - min) / (max - min) over every item in the tab. */
	private static float original(long x, long... values)
	{
		long min = Arrays.stream(values).min().getAsLong();
		long max = Arrays.stream(values).max().getAsLong();
		return (float) (x - min) / (max - min);
	}

	// --- the default reproduces the original colors ---

	@Test
	public void linearDefaultIsTheOriginalFormula()
	{
		long[][] tabs = {
			// placeholders and untradeables are worth 0, so the original min was 0
			{0, 5_000, 120_000, 3_000_000, 400_000_000},
			// every item priced: the original measured from the cheapest
			{1_000, 2_000, 4_000},
			{1_000_000, 1_100_000, 1_200_000},
			{7, 7, 9_999_999_999L},
		};

		for (long[] tab : tabs)
		{
			HeatmapScale s = linear(tab);
			for (long v : tab)
			{
				// exactly equal, not just close
				assertEquals(original(v, tab), s.factor(v), 0f);
			}
		}
	}

	@Test
	public void allEqualValuesAreFullyHot()
	{
		// original divided 0 by 0 here; NaN happened to render the same red as 1.0
		HeatmapScale s = linear(50_000, 50_000, 50_000);
		assertEquals(1f, s.factor(50_000), EPS);
	}

	@Test
	public void singleItemIsFullyHot()
	{
		assertEquals(1f, linear(1_234).factor(1_234), EPS);
	}

	@Test
	public void unpricedItemsAreZero()
	{
		HeatmapScale s = linear(0, 10, 100);
		assertEquals(0f, s.factor(0), EPS);
		assertEquals(0f, linear().factor(500), EPS);
		assertEquals(0f, linear(0, 0).factor(0), EPS);
	}

	@Test
	public void linearClampsValuesBelowThePopulation()
	{
		// e.g. an ignored item cheaper than everything the scale was built from
		assertEquals(0f, linear(1_000, 2_000, 4_000).factor(500), EPS);
	}

	// --- logarithmic ---

	@Test
	public void logarithmicSpreadsOrdersOfMagnitude()
	{
		long[] tab = {5_000, 20_000_000, 400_000_000};
		HeatmapScale lin = scale(ScaleType.LINEAR, ScaleCeiling.HIGHEST, 0, tab);
		HeatmapScale log = scale(ScaleType.LOGARITHMIC, ScaleCeiling.HIGHEST, 0, tab);

		// the "everything is blue" problem: 20m is almost the same color as 5k on linear
		assertTrue(lin.factor(20_000_000) - lin.factor(5_000) < 0.06f);
		// on a log scale they are well apart
		assertTrue(log.factor(20_000_000) - log.factor(5_000) > 0.3f);
		assertEquals(1f, log.factor(400_000_000), EPS);
	}

	@Test
	public void logarithmicIsMonotonic()
	{
		HeatmapScale s = scale(ScaleType.LOGARITHMIC, ScaleCeiling.HIGHEST, 0, 1, 10, 100, 1_000, 1_000_000);
		float prev = -1f;
		for (long v : new long[]{1, 10, 100, 1_000, 1_000_000})
		{
			float f = s.factor(v);
			assertTrue(f > prev);
			prev = f;
		}
	}

	// --- rank ---

	@Test
	public void rankSpreadsEvenly()
	{
		HeatmapScale s = scale(ScaleType.RANK, ScaleCeiling.HIGHEST, 0, 10, 1_000, 5_000, 400_000_000, 2_000_000);
		assertEquals(0f, s.factor(10), EPS);
		assertEquals(0.25f, s.factor(1_000), EPS);
		assertEquals(0.5f, s.factor(5_000), EPS);
		assertEquals(0.75f, s.factor(2_000_000), EPS);
		assertEquals(1f, s.factor(400_000_000), EPS);
	}

	@Test
	public void rankGivesTiesTheSameColor()
	{
		HeatmapScale s = scale(ScaleType.RANK, ScaleCeiling.HIGHEST, 0, 100, 500, 500, 900);
		assertEquals(0f, s.factor(100), EPS);
		assertEquals(0.5f, s.factor(500), EPS);
		assertEquals(1f, s.factor(900), EPS);
	}

	@Test
	public void rankPlacesValuesOutsideThePopulation()
	{
		// e.g. an ignored item that is not part of the ranking
		HeatmapScale s = scale(ScaleType.RANK, ScaleCeiling.HIGHEST, 0, 100, 200, 300);
		float between = s.factor(150);
		assertTrue(between > s.factor(100) && between < s.factor(200));
		assertEquals(0f, s.factor(50), EPS);
		assertEquals(1f, s.factor(1_000_000), EPS);
	}

	@Test
	public void rankWithOneItem()
	{
		HeatmapScale s = scale(ScaleType.RANK, ScaleCeiling.HIGHEST, 0, 700);
		assertEquals(1f, s.factor(700), EPS);
		assertEquals(0f, s.factor(10), EPS);
	}

	// --- top of scale ---

	@Test
	public void percentileCeilingIgnoresOutliers()
	{
		long[] tab = new long[20];
		for (int i = 0; i < 19; i++)
		{
			tab[i] = (i + 1) * 1_000_000L; // 1m..19m
		}
		tab[19] = 400_000_000L; // one huge outlier

		HeatmapScale highest = scale(ScaleType.LINEAR, ScaleCeiling.HIGHEST, 0, tab);
		HeatmapScale p95 = scale(ScaleType.LINEAR, ScaleCeiling.PERCENTILE_95, 0, tab);

		// nearest-rank 95th percentile of 20 values is the 19th: 19m
		assertEquals(19_000_000L, HeatmapScale.ceiling(sorted(tab), ScaleCeiling.PERCENTILE_95, 0));
		assertEquals(1f, p95.factor(19_000_000), EPS);
		assertEquals(1f, p95.factor(400_000_000), EPS);
		// linear runs from the cheapest item (1m) to the ceiling (19m)
		assertEquals(8.5f / 18f, p95.factor(9_500_000), EPS);
		assertTrue(highest.factor(9_500_000) < 0.03f);
	}

	@Test
	public void ninetiethPercentile()
	{
		long[] tab = {1, 2, 3, 4, 5, 6, 7, 8, 9, 10};
		assertEquals(9L, HeatmapScale.ceiling(tab, ScaleCeiling.PERCENTILE_90, 0));
	}

	@Test
	public void fixedCeiling()
	{
		HeatmapScale s = scale(ScaleType.LINEAR, ScaleCeiling.FIXED, 1_000_000, 0, 250_000, 50_000_000);
		assertEquals(0.25f, s.factor(250_000), EPS);
		assertEquals(1f, s.factor(50_000_000), EPS);
	}

	@Test
	public void fixedCeilingWorksWithNoPopulation()
	{
		HeatmapScale s = scale(ScaleType.RANK, ScaleCeiling.FIXED, 1_000, new long[0]);
		assertEquals(0.5f, s.factor(500), EPS);
	}

	@Test
	public void valuesAtOrAboveTheCeilingAreFullyHotOnEveryScale()
	{
		for (ScaleType type : ScaleType.values())
		{
			HeatmapScale s = scale(type, ScaleCeiling.FIXED, 1_000, 10, 100, 5_000, 9_000);
			assertEquals(type.toString(), 1f, s.factor(1_000), 0f);
			assertEquals(type.toString(), 1f, s.factor(5_000), 0f);
			assertEquals(type.toString(), 1f, s.factor(9_000), 0f);
			assertTrue(type.toString(), s.factor(100) < 1f);
		}
	}

	@Test
	public void rankTreatsTiesAtTheTopLikeTheOtherScales()
	{
		assertEquals(1f, scale(ScaleType.RANK, ScaleCeiling.HIGHEST, 0, 100, 900, 900).factor(900), 0f);
		assertEquals(1f, scale(ScaleType.RANK, ScaleCeiling.HIGHEST, 0, 500, 500, 500).factor(500), 0f);
	}

	@Test
	public void rankBelowTheCeilingStillSpreadsEvenly()
	{
		// 5,000 and 9,000 are capped to the ceiling, so 10 and 100 share the range below it
		HeatmapScale s = scale(ScaleType.RANK, ScaleCeiling.FIXED, 1_000, 10, 100, 5_000, 9_000);
		assertEquals(0f, s.factor(10), EPS);
		assertEquals(1f / 3f, s.factor(100), EPS);
	}

	private static long[] sorted(long[] a)
	{
		long[] copy = a.clone();
		Arrays.sort(copy);
		return copy;
	}
}
