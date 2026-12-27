package io.ryoung.heatmap;

import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public enum ScaleType
{
	LINEAR("Linear"),
	LOGARITHMIC("Logarithmic"),
	RANK("Rank");

	private final String name;

	@Override
	public String toString()
	{
		return name;
	}
}
