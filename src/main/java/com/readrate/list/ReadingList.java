package com.readrate.list;

public record ReadingList(long id, long readerId, String username, String name, boolean isPublic, boolean isDefault, int size) {
}
