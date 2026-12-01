package com.nexops.service;

import com.nexops.common.PageResult;
import com.nexops.dto.AssetActionRequest;
import com.nexops.dto.AssetSaveRequest;
import com.nexops.entity.OpsAsset;
import com.nexops.entity.OpsAssetLog;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

public interface OpsAssetService {

    PageResult<OpsAsset> page(long current, long size, String keyword, String category, String status, String scope);

    List<OpsAsset> listActiveOptions();

    OpsAsset create(AssetSaveRequest req);

    OpsAsset update(Long id, AssetSaveRequest req);

    void delete(Long id);

    List<OpsAssetLog> listLogs(Long assetId);

    OpsAsset executeAction(Long id, AssetActionRequest req);

    byte[] buildImportTemplate();

    Map<String, Object> importExcel(MultipartFile file);

    byte[] exportCsv(String keyword, String category, String status);
}
