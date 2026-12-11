# Histórico de versões

A versão fica em `gradle.properties` (`musixVersion`), fonte única. Toda entrega publicada sobe a versão; o Android só atualiza por cima se o número crescer.

## 0.1.0 (2026-12-11)

Primeira versão: casca do MUSIX para o Galaxy Tab S6 Lite.

- Abre o cliente web do servidor em tela cheia, com o login mantido.
- Dois endereços digitados no aparelho (casa e VPN). O app testa os dois, usa o que responde e copia o login entre eles.
- Ao sair do Wi-Fi de casa, liga o Tailscale e o Bluetooth (chave nos ajustes, ligada por padrão). Ao voltar, desliga a VPN que ele ligou.
- Tela de ajustes no visual do MUSIX, com atalho no ícone do app.
