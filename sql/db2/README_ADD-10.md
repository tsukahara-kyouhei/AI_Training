# ADD-10 Db2 DDL・seed SQL 統合メモ

## 状況と注意事項

今回追加したSQLは、リポジトリ内のDDL、フェーズ1調査・設計まとめ、および解決済みのSpring Batch 6.0.2 Db2スキーマをもとに作成しています。Db2 LUW 12.1.5.0（OFFICEOR）では**実行・検証していません**。各SQLファイルの先頭にも、フェーズ3の実機検証対象であることを記載しています。

今回の追加にあたり、担当者Aが作成した `schema/01_masters.sql` ～ `schema/07_other_business.sql`、`schema/90_restart_identity.sql`、既存の `schema/00_run_all.sql` は変更していません。これらのテーブル定義にはまだ `IN` 句を追加していません。表スペースを作成しただけでは、テーブルの配置先は変わりません。

既存の担当者A作成の `README.md` には、32Kページ候補が8表と記載されています。一方、現在のフェーズ1資料では暫定配分を4K=22表、8K=2表、16K=4表、32K=6表としています。表スペースの設計を承認・実行する前に、ADD-01の型確定結果と最終的な行サイズ計算をもとに、古い記載との不一致を解消してください。

スキーマDDLは `IF NOT EXISTS` を付けない `CREATE`、`ALTER TABLE`、`CREATE INDEX` 文です。再実行する前に、`SYSCAT.TABLESPACES`、`SYSCAT.BUFFERPOOLS`、`SYSCAT.CHECKS`、`SYSCAT.INDEXES`、`SYSCAT.SEQUENCES` を確認してください。

`seed/00_reference_data.sql` と `seed/01_validation_data.sql` は、隔離された検証用スキーマだけで使用してください。`MERGE` の照合キーに一致する既存行がある場合、その行を更新することがあります。本番データには使用しないでください。

## ファイルと推奨実行順序

1. Db2管理者と、デフォルトまたは専用のストレージグループ、自動ストレージのパス、容量、ページサイズの割り当て、対象スキーマ、必要な権限を確認します。
2. ADD-01でTEXT/JSONBの移行先型を確定した後、行サイズを再計算します。[`schema/00_tablespace.sql`](./schema/00_tablespace.sql) の4K/8K/16K/32Kの割り当ては暫定案です。
3. 表スペースの割り当てが承認された場合は、テーブルを作成する前に `schema/00_tablespace.sql` を実行します。担当者Aの各 `CREATE TABLE` に、合意した `IN TS_OFFICE_<ページサイズ>` 句を統合する変更も必要です。表スペース作成SQLだけを実行して、テーブルの配置先が変更されたと判断しないでください。
4. 担当者Aの業務DDLを次の順で実行します。`01_masters.sql`、`02_products.sql`、`03_members.sql`、`04_orders.sql`、`05_coupons.sql`、`06_content.sql`、`07_other_business.sql`。
5. 既存のSpring Batch履歴を移行するか決めてから、[`schema/08_spring_batch_metadata.sql`](./schema/08_spring_batch_metadata.sql) を実行します。このファイルを使って既存メタデータを削除・再作成してはいけません。
6. 既存データを事前確認してから、[`schema/09_special_checks_indexes.sql`](./schema/09_special_checks_indexes.sql) を実行します。既存行が11件すべてのCHECK制約を満たし、`LOWER(email)` の値に重複がないことを確認してください。通常の複合インデックス2件はPostgreSQLの部分インデックスと同じものではありません。ワークロードを確認してから採否を決めてください。
7. 隔離された検証用スキーマで、[`seed/00_reference_data.sql`](./seed/00_reference_data.sql)、続けて [`seed/01_validation_data.sql`](./seed/01_validation_data.sql) を実行します。
8. `90_restart_identity.sql` は別に扱います。実際のデータ移行では、移行データをロードした後、アプリケーションを再接続する前に、承認済みのIDENTITY同期を実行します。検証用seedを投入しただけで実行しないでください。

既存の `schema/00_run_all.sql` は担当者Aが作成した静的テンプレートのままで、今回追加したファイルを実行するようには変更していません。統合や実行順序の変更は、別途合意・レビューしてください。

## フェーズ3：実機検証チェックリスト

- `OFFICEOR`、現在のスキーマ、CODESET/Unicode、ストレージグループ、権限、バッファプールと表スペースのページサイズ、および各テーブルの実際の `IN` 配置を確認します。
- Spring Batchの6表・3シーケンス・制約・`TIMESTAMP(9)`・`CLOB` 列を、解決済み6.0.2スキーマと照合します。JobRepositoryの作成・起動・完了・再起動と、JCC経由のタイムスタンプ精度を検証します。
- 正規表現CHECKごとに、正常値・不正値・境界値、NULL許容列のNULL動作、ASCII数字、`#` と16進数字からなる色コードを検証します。
- 大文字・小文字だけが異なる会員メールアドレスの重複を試験します。`SYSCAT.CHECKS`、`SYSCAT.INDEXES`、`SYSCAT.INDEXCOLUSE` の定義を確認します。
- EXPLAINと代表的な検索を使い、お知らせ・商品バリアントの通常インデックスを元の検索ワークロードと照らして評価します。商品バリアント用の候補インデックスは、既存の `product_id` インデックスと重複する可能性があります。
- 隔離スキーマで両方のseed SQLを2回実行し、行数と値を比較します。投入データが制約と外部キーを満たすことを確認します。
- 実行したSQLのログとCLP終了コードを記録します。Db2のDDLは途中まで成功する場合があるため、エラー後に再開する前にカタログを確認してください。
