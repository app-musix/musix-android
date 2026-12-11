# Cria a chave de assinatura do MUSIX Android e a coloca nos secrets do GitHub.
# Rode UMA vez. A senha é digitada aqui e nunca aparece na tela, no repositório ou em chat.
# Guarde a cópia da pasta MUSIX-chave fora do GitHub: perder a chave impede atualizar o app por cima.
$ErrorActionPreference = 'Stop'
$repo = 'app-musix/musix-android'
$dir = Join-Path ([Environment]::GetFolderPath('MyDocuments')) 'MUSIX-chave'
$jks = Join-Path $dir 'musix-release.jks'
if (Test-Path $jks) { throw "Já existe $jks. Não vou sobrescrever." }

$keytool = (Get-Command keytool -ErrorAction SilentlyContinue).Source
if (-not $keytool -and (Test-Path 'C:\Android\jdk')) { $keytool = (Get-ChildItem 'C:\Android\jdk' -Recurse -Filter keytool.exe | Select-Object -First 1).FullName }
if (-not $keytool) { throw 'keytool não encontrado (instale o JDK 17).' }

$secure = Read-Host 'Escolha uma senha para a chave' -AsSecureString
$confirm = Read-Host 'Repita a senha' -AsSecureString
$plain = [Runtime.InteropServices.Marshal]::PtrToStringAuto([Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure))
$again = [Runtime.InteropServices.Marshal]::PtrToStringAuto([Runtime.InteropServices.Marshal]::SecureStringToBSTR($confirm))
if ($plain -ne $again -or $plain.Length -lt 8) { throw 'As senhas diferem ou têm menos de 8 caracteres.' }

New-Item -ItemType Directory -Force $dir | Out-Null
$env:MUSIX_PW = $plain
& $keytool -genkeypair -keystore $jks -alias musix -keyalg RSA -keysize 4096 -validity 36500 `
    -dname 'CN=MUSIX' -storepass:env MUSIX_PW -keypass:env MUSIX_PW
if ($LASTEXITCODE -ne 0) { throw 'keytool falhou.' }

[Convert]::ToBase64String([IO.File]::ReadAllBytes($jks)) | gh secret set ANDROID_KEYSTORE_BASE64 --repo $repo
$plain | gh secret set ANDROID_KEYSTORE_PASSWORD --repo $repo
$plain | gh secret set ANDROID_KEY_PASSWORD --repo $repo
'musix' | gh secret set ANDROID_KEY_ALIAS --repo $repo
Remove-Item Env:MUSIX_PW
Write-Host "Pronto. Faça backup de $dir fora do GitHub (e guarde a senha no gerenciador de senhas)."
