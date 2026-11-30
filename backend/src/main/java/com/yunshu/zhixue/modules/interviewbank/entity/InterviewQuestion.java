package com.yunshu.zhixue.modules.interviewbank.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/**
 * 面试题库（interview_topic 词表本轮搁置，仅存表结构不建实体）。
 * 来源三字段 source_type/source_doc_name/source_seq 只讲出处，编辑不改变（D4-19）。
 */
@TableName("interview_question")
public class InterviewQuestion {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long subjectId;
    private String content;
    /** 参考答案（保留换行，可留空） */
    private String referenceAnswer;
    /** 主题自由文本，NULL=未分类（不比对词表） */
    private String topic;
    /** 1 简单 / 2 中等 / 3 困难 */
    private Integer difficulty;
    /** 半角逗号分隔多标签 */
    private String tags;
    /** 1 知识库文档解析（历史值） / 2 手工录入 / 3 手动导入（Excel） */
    private Integer sourceType;
    /** 来源文档名（Excel 为上传文件名；文件不入库） */
    private String sourceDocName;
    /** 文档内第 N 题（Excel 数据行序号，从 1 开始） */
    private Integer sourceSeq;
    /** 1 已上架 / 2 已下架 */
    private Integer status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    @TableLogic
    private Integer deleteFlag;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getSubjectId() {
        return subjectId;
    }

    public void setSubjectId(Long subjectId) {
        this.subjectId = subjectId;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public String getReferenceAnswer() {
        return referenceAnswer;
    }

    public void setReferenceAnswer(String referenceAnswer) {
        this.referenceAnswer = referenceAnswer;
    }

    public String getTopic() {
        return topic;
    }

    public void setTopic(String topic) {
        this.topic = topic;
    }

    public Integer getDifficulty() {
        return difficulty;
    }

    public void setDifficulty(Integer difficulty) {
        this.difficulty = difficulty;
    }

    public String getTags() {
        return tags;
    }

    public void setTags(String tags) {
        this.tags = tags;
    }

    public Integer getSourceType() {
        return sourceType;
    }

    public void setSourceType(Integer sourceType) {
        this.sourceType = sourceType;
    }

    public String getSourceDocName() {
        return sourceDocName;
    }

    public void setSourceDocName(String sourceDocName) {
        this.sourceDocName = sourceDocName;
    }

    public Integer getSourceSeq() {
        return sourceSeq;
    }

    public void setSourceSeq(Integer sourceSeq) {
        this.sourceSeq = sourceSeq;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }

    public Integer getDeleteFlag() {
        return deleteFlag;
    }

    public void setDeleteFlag(Integer deleteFlag) {
        this.deleteFlag = deleteFlag;
    }
}
