package com.nexops.service;

import com.nexops.entity.SysDictData;
import com.nexops.entity.SysDictType;

import java.util.List;

public interface SysDictService {

    List<SysDictType> listTypes(String keyword);

    SysDictType createType(SysDictType req);

    SysDictType updateType(Long id, SysDictType req);

    void deleteType(Long id);

    List<SysDictData> listDataByType(String dictType, boolean includeDisabled);

    SysDictData createData(SysDictData req);

    SysDictData updateData(Long id, SysDictData req);

    void deleteData(Long id);
}
