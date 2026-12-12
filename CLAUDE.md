# MUSIX Android

App Android nativo e fino (Kotlin, minSdk 33, targetSdk 32 de propósito) que mostra o cliente web do servidor MUSIX num WebView. Plano e decisões: cérebro, `projetos/musix-app-android.md`.

## Mapa rápido
- Preciso de... → Comece por
- Escolha de endereço, VPN, Bluetooth → `net/ConnectionRules.kt` (regras puras, com teste) e `net/ConnectionManager.kt`
- Tela principal e WebView → `ui/MainActivity.kt`
- Tela "sem servidor" com o mini-jogo (igual no desktop e iOS) → `assets/offline.html`
- Ajustes → `ui/SettingsActivity.kt`, `res/layout/activity_settings.xml`
- Versão → `gradle.properties` (`musixVersion`, fonte única) e `CHANGELOG.md`
- Build e Release → `.github/workflows/build.yml`
- Criar a chave de assinatura → `scripts/criar-chave.ps1` (o Rodrigo roda; a senha nunca passa por chat)

## Comandos
- `./gradlew testDebugUnitTest lintDebug assembleDebug`
- APK de debug: `app/build/outputs/apk/debug/`. Instala como `musix.android.dev`, ao lado do app publicado.

## Convenções
- **Nunca colocar endereço de servidor (casa ou VPN) no código, nos testes, no APK ou em PR.** Eles são digitados nos ajustes e ficam só no aparelho.
- Regra nova de conexão: primeiro em `ConnectionRules` com teste, depois no `ConnectionManager`.
- Branch + PR; nunca push em `main`. Todo PR que muda o contrato com o cliente atualiza `projetos/musix-paridade.md` no cérebro.
- Toda entrega publicada sobe `musixVersion` (o CI recusa versão menor que a última) e ganha seção no `CHANGELOG.md`.
- PRs e issues só neste repositório (`gh ... --repo app-musix/musix-android`).
- Os endereços ficam nas preferências `musix` do aparelho e entram no backup do Android da conta Google do usuário (`data_extraction_rules.xml`), só eles; nunca no repositório.
- Sem segredos no repo; chave de assinatura só nos secrets do GitHub.
