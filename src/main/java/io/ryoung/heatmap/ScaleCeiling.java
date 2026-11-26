package io.ryoung.heatmap;

import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public enum ScaleCeiling
{
	HIGHEST("Highest item"),
	PERCENTILE_95("95th percentile"),
	PERCENTILE_90("90th percentile"),
	FIXED("Fixed value");

	private final String name;

	@Override
	public String toString()
	{
		return name;
	}
}
