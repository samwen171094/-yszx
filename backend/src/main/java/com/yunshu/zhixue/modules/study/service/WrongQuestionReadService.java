package com.yunshu.zhixue.modules.study.service;

/**
 * 错题只读统计门面：跨模块取数只经本接口返回数值，不暴露 Mapper/实体（02 §3.2 依赖规则）。
 * 供个人中心（P-M01）错题计数消费；错题本业务后续在此模块扩展。
 */
public interface WrongQuestionReadService {

    /** 学员错题总数（含待复习与已掌握）。 */
    long countByStudent(long studentId);
}
