package com.cqcnihao.bigx.auth.service;

import com.cqcnihao.bigx.auth.dto.DeptDTO;
import com.cqcnihao.bigx.auth.dto.DeptVO;

import java.util.List;

public interface DeptService {

    List<DeptVO> tree();

    List<DeptVO> listEnabled();

    DeptVO getById(Long id);

    DeptVO create(DeptDTO dto);

    DeptVO update(DeptDTO dto);

    void delete(Long id);
}