package ru.namibios;

import lombok.AllArgsConstructor;

import java.util.List;

@AllArgsConstructor
public class FilterChain {

    private final List<Filter> filterList;

    public boolean isBlock() {
        for (Filter filter : filterList) {
            if (!filter.isValid()) {
                return true;
            }
        }
        return false;
    }
}