package com.ecommerce.dto;

import java.util.List;

import org.springframework.data.domain.Page;

import lombok.Getter;

@Getter
public class PageResponse<T> {

    private final List<T> content;

    private final int pageNumber;

    private final int pageSize;

    private final long totalElements;

    private final int totalPages;

    private final int numberOfElements;

    private final boolean first;

    private final boolean last;

    private final boolean empty;

    public PageResponse(Page<T> page) {

        this.content = page.getContent();

        this.pageNumber = page.getNumber();

        this.pageSize = page.getSize();

        this.totalElements = page.getTotalElements();

        this.totalPages = page.getTotalPages();

        this.numberOfElements = page.getNumberOfElements();

        this.first = page.isFirst();

        this.last = page.isLast();

        this.empty = page.isEmpty();
    }
}