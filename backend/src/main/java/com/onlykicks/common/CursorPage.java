package com.onlykicks.common;

import java.util.List;

public record CursorPage<T>(List<T> items, String nextCursor, Long total) {
}
