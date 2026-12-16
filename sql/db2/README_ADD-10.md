# ADD-10 Db2 DDL・seed SQL 統合メモ

## 状況と注意事項

リポジトリ内のDDL、フェーズ1調査・設計まとめ、解決済みのSpring Batch 6.0.2 Db2スキーマをもとにフェーズ3統合内容を整備しています。Db2 LUW 12.1.5.0（OFFICEOR）への実行・検証はこの時点では完了していません。

業務DDL 28表とSpring Batch 6表の合計34テーブルに確定表スペースを反映済みです。各DDLには対応する `IN TS_OFFICE_<ページサイズ>` を追加しています。表スペース作成だけではテーブル配置は変わらないため、`00_tablespace.sql` の承認・実行後に対象DDLを実行してください。

ADD-01は確定済みです。`orders.payment_instruction` は `VARCHAR(4000 CODEUNITS32)` です。確定割り当ては4K=23表、8K=2表、16K=3表、32K=6表（計34表）です。

既存の `README.md` に記載された「32K候補8表」とフェーズ1時点の暫定配分（4K=22、8K=2、16K=4、32K=6）は、上記の確定配分へ更新済みとして扱ってください。

スキーマDDLは `IF NOT EXISTS` を付けない `CREATE`、`ALTER TABLE`、`CREATE INDEX` 文です。再実行前に、`SYSCAT.TABLESPACES`、`SYSCAT.BUFFERPOOLS`、`SYSCAT.CHECKS`、`SYSCAT.INDEXES`、`SYSCAT.SEQUENCES` を確認してください。

`seed/00_reference_data.sql` と `seed/01_validation_data.sql` は隔離された検証用スキーマ限定です。本番データや共有環境では使用しないでください。

## ファイルと推奨実行順序

1. Db2管理者と、デフォルトまたは専用のストレージグループ、自動ストレージのパス、容量、ページサイズの割り当て、対象スキーマ、必要な権限を確認します。
2. `00_tablespace.sql` を承認・事前確認後に実行し、続いて業務DDLを実行します。業務DDLの順序は `01_masters.sql`、`02_products.sql`、`03_members.sql`、`04_orders.sql`、`05_coupons.sql`、`06_content.sql`、`07_other_business.sql` とします。
3. 既存のSpring Batch履歴を移行するか決めた後、`08_spring_batch_metadata.sql` を実行します。既存履歴を削除・再作成しないでください。
4. 既存データを事前確認し、CHECKを満たし、CASE不一致を含むメール重複がないことを確認してから、`09_special_checks_indexes.sql` を実行します。候補インデックスの採否と式インデックスの互換性は実機確認が必要です。
5. 隔離検証スキーマで `seed/00_reference_data.sql`、続けて `seed/01_validation_data.sql` を実行します。本番データ、共有スキーマ、アプリ接続先への投入は禁止です。
6. `90_restart_identity.sql` は一括初期投入フローから除外します。実データロード後、アプリケーション・バッチへの接続を停止した状態で別途レビュー・置換・実行してください。

統合テンプレートは `schema/00_run_all.sql` に移行済みです。Db2 CLPでは `db2 -tvf <file>.sql` を想定しますが、実行前に承認済みスキーマ名とカタログ状態を確認してください。

## フェーズ3：実機検証チェックリスト

- `OFFICEOR`、現在のスキーマ、CODESET/Unicode、ストレージグループ、権限、バッファプールと表スペースのページサイズ、および各テーブルの実際の `IN` 配置を確認します。
- Spring Batchの6表・3シーケンス・制約・`TIMESTAMP(6)`・`CLOB` 列を、解決済み6.0.2スキーマと照合します。日時8列はすべて `TIMESTAMP(6)` に統一されています。JobRepositoryの作成・起動・完了・再起動と、JCC経由のタイムスタンプ精度を検証します。
- 正規表現CHECKごとに、正常値・不正値・境界値、NULL許容列のNULL動作、ASCII数字、`#` と16進数字からなる色コードを検証します。
- 大文字・小文字だけが異なる会員メールアドレスの重複を試験します。`SYSCAT.CHECKS`、`SYSCAT.INDEXES`、`SYSCAT.INDEXCOLUSE` の定義を確認します。
- EXPLAINと代表的な検索を使い、お知らせ・商品バリアントの通常インデックスを元の検索ワークロードと照らして評価します。商品バリアント用の候補インデックスは、既存の `product_id` インデックスと重複する可能性があります。
- 隔離スキーマで両方のseed SQLを2回実行し、行数と値を比較します。投入データが制約と外部キーを満たすことを確認します。
- 実行したSQLのログとCLP終了コードを記録します。Db2のDDLは途中まで成功する場合があるため、エラー後に再開する前にカタログを確認してください。
