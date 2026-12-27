/*
 * Copyright (c) 2019, Ron Young <https://github.com/raiyni>
 * All rights reserved.
 *
 *  Redistribution and use in source and binary forms, with or without
 *  modification, are permitted provided that the following conditions are met:
 *
 * 1. Redistributions of source code must retain the above copyright notice, this
 *     list of conditions and the following disclaimer.
 * 2. Redistributions in binary form must reproduce the above copyright notice,
 *     this list of conditions and the following disclaimer in the documentation
 *     and/or other materials provided with the distribution.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS" AND
 * ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE IMPLIED
 * WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE
 * DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNER OR CONTRIBUTORS BE LIABLE FOR
 * ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES
 * (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES;
 * LOSS OF USE, DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND
 * ON ANY THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT
 * (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS
 * SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */

package io.ryoung.heatmap;

import java.text.ParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import javax.inject.Inject;
import lombok.Getter;
import net.runelite.api.Constants;
import net.runelite.api.Item;
import net.runelite.api.ItemID;
import net.runelite.client.game.ItemManager;
import net.runelite.client.util.QuantityFormatter;

public class HeatmapCalculation
{
	private final ItemManager itemManager;
	private final HeatmapConfig config;

	@Getter
	private final Map<Integer, HeatmapItem> heatmapItems = new HashMap<>();

	private Item[] lastItems;

	@Inject
	private HeatmapCalculation(ItemManager itemManager, HeatmapConfig config)
	{
		this.itemManager = itemManager;
		this.config = config;
	}

	void calculate(Item[] items)
	{
		lastItems = items;
		recalculate();
	}

	/**
	 * Recalculate from the last items seen, e.g. after a config change.
	 * Must be called on the client thread.
	 */
	void recalculate()
	{
		final Item[] items = lastItems;
		heatmapItems.clear();
		if (items == null)
		{
			return;
		}

		for (final Item item : items)
		{
			final int qty = item.getQuantity();
			final int id = item.getId();

			final HeatmapItem hItem = new HeatmapItem();
			hItem.setId(id);
			hItem.setQuantity(qty);
			heatmapItems.put(item.getId(), hItem);

			if (id <= 0 || qty == 0)
			{
				continue;
			}

			switch (id)
			{
				case ItemID.COINS_995:
					hItem.setAlchPrice(qty);
					hItem.setGePrice(qty);
					break;
				case ItemID.PLATINUM_TOKEN:
					hItem.setGePrice(qty * 1000L);
					hItem.setAlchPrice(qty * 1000L);
					break;
				default:
					final long storePrice = itemManager.getItemComposition(id).getPrice();
					final long alchPrice = (long) (storePrice * Constants.HIGH_ALCHEMY_MULTIPLIER);

					hItem.setGePrice(itemManager.getItemPrice(id) * qty);
					hItem.setAlchPrice(alchPrice * qty);
					break;
			}
		}

		normalizeItems();
	}

	private void normalizeItems()
	{
		final List<Pattern> ignoredPatterns = parsePatterns(config.ignoredItems());
		final List<Long> geValues = new ArrayList<>();
		final List<Long> alchValues = new ArrayList<>();

		for (HeatmapItem hItem : heatmapItems.values())
		{
			if (!isIgnored(hItem, ignoredPatterns))
			{
				geValues.add(hItem.getGePrice());
				alchValues.add(hItem.getAlchPrice());
			}
		}

		final HeatmapScale geScale = buildScale(geValues);
		final HeatmapScale alchScale = buildScale(alchValues);

		for (HeatmapItem hItem : heatmapItems.values())
		{
			hItem.setGeFactor(geScale.factor(hItem.getGePrice()));
			hItem.setAlchFactor(alchScale.factor(hItem.getAlchPrice()));
		}
	}

	private HeatmapScale buildScale(List<Long> values)
	{
		final long[] population = values.stream().mapToLong(Long::longValue).toArray();
		return HeatmapScale.build(population, config.scaleType(), config.scaleCeiling(), parseGp(config.fixedCeiling()));
	}

	private boolean isIgnored(HeatmapItem hItem, List<Pattern> ignoredPatterns)
	{
		final int id = hItem.getId();
		if (id <= 0 || hItem.getQuantity() == 0)
		{
			// empty slots and placeholders are worth 0 and are never left out
			return false;
		}

		if (config.ignoreCurrency() && (id == ItemID.COINS_995 || id == ItemID.PLATINUM_TOKEN))
		{
			return true;
		}

		return !ignoredPatterns.isEmpty()
			&& matchesAny(ignoredPatterns, itemManager.getItemComposition(id).getName());
	}

	/**
	 * Reads a gp amount such as "250000", "100k", "2.5m" or "1b".
	 * Returns 0 if it is empty, negative or cannot be read.
	 */
	static long parseGp(String text)
	{
		if (text == null)
		{
			return 0;
		}

		final String cleaned = text.replaceAll("\\s+", "").replaceFirst("(?i)gp$", "");
		if (cleaned.isEmpty())
		{
			return 0;
		}

		try
		{
			return Math.max(0, QuantityFormatter.parseQuantity(cleaned));
		}
		catch (ParseException e)
		{
			return 0;
		}
	}

	/**
	 * Splits the ignore list on commas and new lines. Each entry matches a whole item
	 * name, ignoring case, with * standing for any run of characters.
	 */
	static List<Pattern> parsePatterns(String text)
	{
		final List<Pattern> patterns = new ArrayList<>();
		if (text == null)
		{
			return patterns;
		}

		for (String entry : text.split("[,\\n]"))
		{
			final String trimmed = entry.trim();
			if (trimmed.isEmpty())
			{
				continue;
			}

			final String[] literals = trimmed.split("\\*", -1);
			final StringBuilder regex = new StringBuilder();
			for (int i = 0; i < literals.length; i++)
			{
				if (i > 0)
				{
					regex.append(".*");
				}
				regex.append(Pattern.quote(literals[i]));
			}
			patterns.add(Pattern.compile(regex.toString(), Pattern.CASE_INSENSITIVE));
		}
		return patterns;
	}

	static boolean matchesAny(List<Pattern> patterns, String name)
	{
		if (name == null)
		{
			return false;
		}

		for (Pattern pattern : patterns)
		{
			if (pattern.matcher(name).matches())
			{
				return true;
			}
		}
		return false;
	}
}
