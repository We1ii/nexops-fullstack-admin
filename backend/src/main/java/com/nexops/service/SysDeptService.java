package com.nexops.service;

import com.nexops.entity.SysDept;

import java.util.List;

public interface SysDeptService {

    List<SysDept> tree(String keyword);

    SysDept create(SysDept req);

    SysDept update(Long id, SysDept req);

    void delete(Long id);
}
