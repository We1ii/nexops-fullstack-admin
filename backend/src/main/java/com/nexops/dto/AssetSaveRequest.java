package com.nexops.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class AssetSaveRequest {
    @NotBlank(message = "资产编号不能为空")
    private String assetCode;

    @NotBlank(message = "资产名称不能为空")
    private String assetName;

    @NotBlank(message = "资产分类不能为空")
    private String category;

    private String brandModel;
    private String serialNumber;
    private String location;
    private String status = "IDLE";
    private Long ownerId;
    private String department;
    private LocalDate purchaseDate;
    private BigDecimal purchasePrice;
    private String remark;
}
