package com.nexops.dto;

import com.alibaba.excel.annotation.ExcelProperty;
import com.alibaba.excel.annotation.write.style.ColumnWidth;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class AssetExcelRow {

    @ColumnWidth(18)
    @ExcelProperty("资产编号*")
    private String assetCode;

    @ColumnWidth(24)
    @ExcelProperty("资产名称*")
    private String assetName;

    @ColumnWidth(16)
    @ExcelProperty("分类*(SERVER/LAPTOP/NETWORK/MONITOR/LICENSE)")
    private String category;

    @ColumnWidth(22)
    @ExcelProperty("品牌型号")
    private String brandModel;

    @ColumnWidth(18)
    @ExcelProperty("序列号")
    private String serialNumber;

    @ColumnWidth(20)
    @ExcelProperty("存放位置")
    private String location;

    @ColumnWidth(16)
    @ExcelProperty("所属部门")
    private String department;

    @ColumnWidth(14)
    @ExcelProperty("采购金额")
    private String purchasePrice;

    @ColumnWidth(24)
    @ExcelProperty("备注")
    private String remark;
}
