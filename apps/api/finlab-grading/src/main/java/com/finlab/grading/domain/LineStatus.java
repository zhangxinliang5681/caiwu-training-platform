package com.finlab.grading.domain;

/** 单科目判分结论：正确 / 金额错 / 方向反 / 未填（缺失或零余额）。 */
public enum LineStatus { CORRECT, WRONG_AMOUNT, WRONG_DIRECTION, MISSING }
