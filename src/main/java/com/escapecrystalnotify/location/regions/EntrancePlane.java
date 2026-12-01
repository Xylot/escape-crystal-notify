package com.escapecrystalnotify.location.regions;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum EntrancePlane
{
	ANY(null),
	GROUND(0),
	FIRST_FLOOR(1),
	SECOND_FLOOR(2),
	THIRD_FLOOR(3);

	private final Integer planeLevel;

	public boolean matchesPlane(int playerPlane)
	{
		return this.planeLevel == null || this.planeLevel == playerPlane;
	}
}
