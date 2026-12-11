$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path $PSScriptRoot -Parent
$supplierRoot = Join-Path $projectRoot 'supplier-data'
New-Item -ItemType Directory -Force -Path $supplierRoot | Out-Null

Invoke-WebRequest -UseBasicParsing -TimeoutSec 300 -Uri 'https://www.iek.ru/local/cron/xmlapi/logisticsPrice.xml' -OutFile (Join-Path $supplierRoot 'IEK-logisticsPrice.xml')
Invoke-WebRequest -UseBasicParsing -TimeoutSec 300 -Uri 'https://www.iek.ru/local/cron/xmlapi/etimPrice.xml' -OutFile (Join-Path $supplierRoot 'IEK-etimPrice.xml')
node (Join-Path $PSScriptRoot 'import-iek.mjs')

Invoke-WebRequest -UseBasicParsing -TimeoutSec 300 -Uri 'https://files.keaz.ru/uploads/products.yml' -OutFile (Join-Path $supplierRoot 'KEAZ-products.yml')
node (Join-Path $PSScriptRoot 'import-yml.mjs') (Join-Path $supplierRoot 'KEAZ-products.yml') 'KEAZ official YML'

Invoke-WebRequest -UseBasicParsing -TimeoutSec 300 -Uri 'https://api.systeme.ru/product-file/download-complex?type=packing' -OutFile (Join-Path $supplierRoot 'Systeme-logistics.csv')
node (Join-Path $PSScriptRoot 'import-systeme-logistics.mjs') (Join-Path $supplierRoot 'Systeme-logistics.csv')
