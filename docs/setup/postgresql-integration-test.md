# PostgreSQL Integration Test 環境変数の設定について

## 1.概要
本プロジェクトでは、PostgreSQLを使用するIntegration Test (結合テスト)を実施するために、環境変数の設定が必要です。
テスト実行時に、以下の環境変数を使用してPostgreSQLへの接続情報を取得します。

| 環境変数名 | 用途 |
| OFFICE_ORDER_PG_TEST_URL | PostgreSQLの接続先URL |
| OFFICE_ORDER_PG_TEST_USERNAME | PostgreSQLのユーザー名 |
| OFFICE_ORDER_PG_TEST_PASSWORD | PostgreSQLのパスワード |

環境変数は各自のVS Codeの設定ファイル(settings.json)に設定してください。

## 2. 環境変数の設定
### 2-1. settings.jsonを開く
プロジェクトのルートフォルダにある.vscodeフォルダを開きます。
.vscodeフォルダが存在しない場合は、新しく作成してください。
その中にsettings.jsonというファイルを作成します。

### 2-2. settings.jsonに以下を記載する
```json
{
    "java.configuration.updateBuildConfiguration": "interactive",
    "java.test.config": [
        {
            "name": "postgreSQL Integration Test",
            "workingDirectory": "${workspaceFolder}",
            "env": {
                "OFFICE_ORDER_PG_TEST_URL": "jdbc:postgresql://localhost:5432/office_order?sslmode=disable",
                "OFFICE_ORDER_PG_TEST_USERNAME": "office_order",
                "OFFICE_ORDER_PG_TEST_PASSWORD": "office_order"
            }
        }
    ]
}
```

※すでにsetting.jsonが存在する場合は、既存の設定を消さずにjava.test.configを追加してください。
