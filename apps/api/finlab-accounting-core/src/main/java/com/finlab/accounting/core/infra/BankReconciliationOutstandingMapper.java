package com.finlab.accounting.core.infra;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface BankReconciliationOutstandingMapper extends BaseMapper<BankReconciliationOutstandingPO> {}
