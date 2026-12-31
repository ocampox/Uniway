package com.uniway.dto;

/**
 * DTO for user search query parameters
 * Used to encapsulate search filters and query string
 */
public class SearchQueryDto {
    
    private String query; // Search string (name or email)
    private String program; // Optional filter by program
    private Integer page; // Page number for pagination (default 0)
    private Integer size; // Page size (default 50)
    
    // Constructors
    public SearchQueryDto() {
        this.page = 0;
        this.size = 50;
    }
    
    public SearchQueryDto(String query) {
        this.query = query;
        this.page = 0;
        this.size = 50;
    }
    
    public SearchQueryDto(String query, String program) {
        this.query = query;
        this.program = program;
        this.page = 0;
        this.size = 50;
    }
    
    public SearchQueryDto(String query, String program, Integer page, Integer size) {
        this.query = query;
        this.program = program;
        this.page = page != null ? page : 0;
        this.size = size != null ? size : 50;
    }
    
    // Getters and Setters
    public String getQuery() {
        return query;
    }
    
    public void setQuery(String query) {
        this.query = query;
    }
    
    public String getProgram() {
        return program;
    }
    
    public void setProgram(String program) {
        this.program = program;
    }
    
    public Integer getPage() {
        return page;
    }
    
    public void setPage(Integer page) {
        this.page = page;
    }
    
    public Integer getSize() {
        return size;
    }
    
    public void setSize(Integer size) {
        this.size = size;
    }
}
