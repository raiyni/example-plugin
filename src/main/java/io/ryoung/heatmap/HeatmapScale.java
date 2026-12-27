package io.ryoung.heatmap;

import java.util.Arrays;

/**
 * Maps item values onto a 0-1 heat factor (0 = coolest, 1 = hottest).
 * <p>
 * The scale is built from the values of the items in the current view, leaving out
 * any the user has chosen to ignore. Unpriced items count as 0. Anything at or above
 * the ceiling is fully hot. Values that are not part of the population, such as
 * ignored items, can still be mapped and are clamped the same way.
 */
final class HeatmapScale
{
	private final ScaleType type;
	// lowest value in the population, 0 if any of it is unpriced; where LINEAR starts
	private final long floor;
	private final long ceiling;
	// priced population values clamped to the ceiling, ascending; only used by RANK
	private final long[] sorted;

	private HeatmapScale(ScaleType type, long floor, long ceiling, long[] sorted)
	{
		this.type = type;
		this.floor = floor;
		this.ceiling = ceiling;
		this.sorted = sorted;
	}

	static HeatmapScale build(long[] population, ScaleType type, ScaleCeiling ceilingType, long fixedCeiling)
	{
		final long floor = Math.max(0, Arrays.stream(population).min().orElse(0));
		final long[] priced = Arrays.stream(population).filter(v -> v > 0).sorted().toArray();
		final long ceiling = ceiling(priced, ceilingType, fixedCeiling);
		final long[] clamped = Arrays.stream(priced).map(v -> Math.min(v, ceiling)).toArray();
		return new HeatmapScale(type, floor, ceiling, clamped);
	}

	static long ceiling(long[] sortedPriced, ScaleCeiling ceilingType, long fixedCeiling)
	{
		if (ceilingType == ScaleCeiling.FIXED && fixedCeiling > 0)
		{
			return fixedCeiling;
		}

		final int n = sortedPriced.length;
		if (n == 0)
		{
			return 0;
		}

		switch (ceilingType)
		{
			case PERCENTILE_95:
				return nearestRank(sortedPriced, 0.95);
			case PERCENTILE_90:
				return nearestRank(sortedPriced, 0.90);
			case HIGHEST:
			case FIXED:
			default:
				return sortedPriced[n - 1];
		}
	}

	private static long nearestRank(long[] sorted, double p)
	{
		// small epsilon so e.g. 0.95 * 20 lands on 19 despite floating-point error
		final int idx = (int) Math.ceil(p * sorted.length - 1e-9) - 1;
		return sorted[Math.max(0, Math.min(sorted.length - 1, idx))];
	}

	float factor(long value)
	{
		if (value <= 0 || ceiling <= 0)
		{
			return 0f;
		}

		if (value >= ceiling)
		{
			return 1f;
		}

		switch (type)
		{
			case LOGARITHMIC:
				return (float) (Math.log1p(value) / Math.log1p(ceiling));
			case RANK:
				// with nothing to rank against, e.g. every item ignored, use linear
				return sorted.length > 0 ? rank(value) : linear(value);
			case LINEAR:
			default:
				return linear(value);
		}
	}

	/** The plugin's original formula, (value - min) / (max - min), for a value below the ceiling. */
	private float linear(long value)
	{
		if (floor >= ceiling)
		{
			return 0f;
		}

		return Math.max(0f, (float) (value - floor) / (ceiling - floor));
	}

	/**
	 * Position of a value below the ceiling within the population, as a 0-1 fraction.
	 * Equal values share the middle of their run, so ties get the same color.
	 */
	private float rank(long v)
	{
		final int n = sorted.length;
		if (n == 1)
		{
			return v >= sorted[0] ? 1f : 0f;
		}

		final int below = lowerBound(sorted, v);
		final int atOrBelow = lowerBound(sorted, v + 1);
		final double position = atOrBelow > below
			? (below + atOrBelow - 1) / 2.0
			: below - 0.5;
		return (float) Math.max(0, Math.min(1, position / (n - 1)));
	}

	/** Number of elements strictly less than key. */
	private static int lowerBound(long[] a, long key)
	{
		int lo = 0, hi = a.length;
		while (lo < hi)
		{
			final int mid = (lo + hi) >>> 1;
			if (a[mid] < key)
			{
				lo = mid + 1;
			}
			else
			{
				hi = mid;
			}
		}
		return lo;
	}
}
