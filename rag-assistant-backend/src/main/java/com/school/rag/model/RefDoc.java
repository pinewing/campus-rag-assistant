package com.school.rag.model;

/** 文献条目（示例库），对应 t_reference_doc。kind：journal / conference / book / thesis。 */
public class RefDoc {

    private Long id;
    private String title;
    private String authors;
    private Integer year;
    private String source;
    private String kind;
    private String abstractText;
    private String keywords;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getAuthors() { return authors; }
    public void setAuthors(String authors) { this.authors = authors; }
    public Integer getYear() { return year; }
    public void setYear(Integer year) { this.year = year; }
    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
    public String getKind() { return kind; }
    public void setKind(String kind) { this.kind = kind; }
    public String getAbstractText() { return abstractText; }
    public void setAbstractText(String abstractText) { this.abstractText = abstractText; }
    public String getKeywords() { return keywords; }
    public void setKeywords(String keywords) { this.keywords = keywords; }
}