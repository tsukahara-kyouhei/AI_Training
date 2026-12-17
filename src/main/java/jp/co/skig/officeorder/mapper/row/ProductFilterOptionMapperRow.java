package jp.co.skig.officeorder.mapper.row;

import org.apache.el.lang.ELArithmetic.LongDelegate;

/**
 * カテゴリ固有絞り込みに表示する選択肢。
 */
public record ProductFilterOptionMapperRow(
                Long optionId,
                String displayName) {
}
