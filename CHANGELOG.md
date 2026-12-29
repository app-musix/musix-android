# Histórico de versões

A versão fica em `gradle.properties` (`musixVersion`), fonte única. Toda entrega publicada sobe a versão; o Android só atualiza por cima se o número crescer.

## 0.10.7 (2026-12-29)

- **Desligar VPN ao voltar para o Wi-Fi de casa (endereço único):** o app aprende automaticamente a assinatura da rede Wi-Fi de casa (gateway + DNS IPv4 via `LinkProperties`, salva só no aparelho e sem precisar de permissão de localização) quando conecta em casa sem VPN. Ao voltar para esse Wi-Fi com o Tailscale ligado, o app reconhece a rede de casa e desliga a VPN automaticamente; em qualquer outro Wi-Fi externo, mantém a VPN ligada.

## 0.10.6 (2026-12-29)

- **Diagnóstico na tela "sem servidor":** exibe o código do erro e o motivo na frente (ex.: `DNS_NXDOMAIN`, `TIMEOUT`, `TLS_ERROR`, `CONN_REFUSED`, `WEB_...`) no lugar do aviso genérico.

## 0.10.5 (2026-12-29)

- **HTTPS local (CA instalada no aparelho):** `network_security_config.xml` passa a confiar nas CAs do usuário (`<certificates src="user" />`) além das raízes do sistema, permitindo usar domínios internos em HTTPS sem erro de certificado no teste de conexão nem no WebView.
- **Endereço único (casa e VPN iguais):** quando o campo de VPN fica vazio ou igual ao endereço de casa (uso com Split DNS no Tailscale), o app reutiliza o mesmo endereço na VPN e não testa a rota padrão como "casa" enquanto a VPN está ligada, evitando o loop de ligar e desligar a VPN fora de casa.

## 0.10.4 (2026-12-12)

- **Corrigido:** a VPN não desligava em casa. Desde a 0.10.1 o endereço de casa era testado só por uma conexão presa ao Wi-Fi, e o Android recusa esse tipo de conexão quando a VPN do Tailscale está ligada; o teste falhava sempre e o app achava que não estava em casa. Agora testa primeiro pela rota normal (a VPN só leva o tráfego dela) e depois presa ao Wi-Fi. A falha do teste passa a aparecer no log (`MusixReach`).

## 0.10.3 (2026-12-12)

- **Corrigido:** a VPN seguia ligada ao voltar para casa. Se o primeiro teste do endereço de casa falhasse (Wi-Fi ainda subindo), o app escolhia a VPN e nunca testava de novo. Agora, enquanto estiver na VPN com Wi-Fi disponível, repete o teste (1, 2, 4, 8, depois a cada 15 s) e desliga a VPN quando o endereço de casa responder.

## 0.10.2 (2026-12-12)

- **Muda a regra (pedido do Rodrigo):** em casa, com o servidor local respondendo pelo Wi-Fi, o app desliga a VPN mesmo que ela tenha sido ligada à mão. Antes só desligava a que ele mesmo ligou, e uma VPN ligada fora do app ficava para sempre. A chave "Ligar VPN e Bluetooth ao sair do Wi-Fi" desligada continua não mexendo em nada.
- **Corrigido:** a VPN continuava ligada em casa. O app esquecia que tinha ligado a VPN assim que mandava desligar, mesmo sem a VPN cair; se o primeiro pedido falhasse, nunca tentava de novo. Agora só esquece quando a VPN realmente caiu, confere 4 segundos depois e repete o pedido de desligar enquanto ela estiver ligada.

## 0.10.1 (2026-12-12)

- **Corrigido:** ao voltar para o Wi-Fi de casa com a VPN ligada pelo app, a VPN não desligava. O teste do endereço de casa passava pela própria VPN e falhava, então o app achava que ainda estava fora. Agora, com Wi-Fi disponível, o endereço de casa é testado pelo Wi-Fi, fora da VPN; respondendo, o app usa o endereço local e desliga a VPN que ele mesmo ligou.

## 0.10.0 (2026-12-12)

- **Tela "sem servidor" nova**, no estilo do MUSIX, no lugar do aviso simples: grelha, microfone com os raios rosa e o mini-jogo **Eco** (toque quando a onda que sai do microfone passar pelo anel; o recorde fica no aparelho). Continua tentando sozinha e tem "Tentar de novo" e "Ajustes". É a mesma página do desktop e do iPhone (`assets/offline.html`). Escondida, a animação para.

## 0.9.0 (2026-12-11)

- **Protetor de tela** para o tablet no suporte carregando: capa grande, faixa e artista sobre fundo escuro, com um deslocamento lento para não marcar a tela. Ativar em Configurações > Tela > Protetor de tela > MUSIX.

## 0.8.0 (2026-12-11)

- **Botão nas Configurações rápidas** (puxe a barra de cima > editar > MUSIX): toca e pausa, fica aceso enquanto toca e mostra a faixa. Com o app fechado, abre o MUSIX e continua de onde parou.
- Novo atalho ao segurar o ícone: **Aleatório** (embaralha a fila e toca).

## 0.7.0 (2026-12-11)

- **Widget de mini player** na tela inicial (segure a tela inicial > Widgets > MUSIX). Pequeno: capa, faixa e anterior/tocar/próxima. Aumentando a altura, fica grande com capa maior e artista. Com o app fechado, o play abre o MUSIX e continua de onde parou.
- Primeira dependência de interface: Glance (Jetpack), só para o widget.

## 0.6.0 (2026-12-11)

- Tela de bloqueio e notificação: capa padrão com o logo do MUSIX quando a faixa não tem capa; ícone pequeno com a silhueta do logo.
- Botões extras no player do sistema: **Favoritar**, **Repetir** (desligado, fila, faixa) e **Aleatório**. Exigem o servidor 3.44.0 ou mais novo. O Android mostra os dois primeiros; o terceiro aparece onde houver espaço.

## 0.5.0 (2026-12-11)

- Atalhos ao segurar o ícone: **Continuar tocando** (retoma a fila de onde parou), **Favoritas** e **Ajustes**. Com o servidor 3.43.0 ou mais novo, o MUSIX também retoma a música do ponto em que estava quando o app foi fechado.

## 0.4.0 (2026-12-11)

- Controles de mídia nativos: notificação e tela de bloqueio com capa, título, anterior, play/pause, próxima e barra de posição; botões do fone e do carro; pausa ao desconectar o fone. O som continua saindo do cliente web, e o app só mostra e comanda a reprodução. O Android pede a permissão de notificações na primeira abertura.

## 0.3.1 (2026-12-11)

- Os endereços entram no backup do Android (conta Google do próprio usuário) e voltam depois de reinstalar o app ou trocar de aparelho. Atualizar por cima já mantinha tudo. Só os ajustes entram, o login do cliente não.

## 0.3.0 (2026-12-11)

- Atualização pelo próprio app: a aba "Android app" mostra quando há versão nova, baixa o APK do GitHub, confere o SHA-256 e abre o instalador do Android (que pede a confirmação). Na primeira vez o Android pede para permitir a instalação de apps pelo MUSIX.

## 0.2.0 (2026-12-11)

- Os ajustes do app agora aparecem dentro das configurações do MUSIX (aba "Android app", logo abaixo de Accounts), por uma ponte `window.MusixAndroid`. A tela nativa continua como reserva quando o servidor não responde. Exige o servidor 3.40.0 ou mais novo para mostrar a aba.

## 0.1.0 (2026-12-11)

Primeira versão: casca do MUSIX para o Galaxy Tab S6 Lite.

- Abre o cliente web do servidor em tela cheia, com o login mantido.
- Dois endereços digitados no aparelho (casa e VPN). O app testa os dois, usa o que responde e copia o login entre eles.
- Ao sair do Wi-Fi de casa, liga o Tailscale e o Bluetooth (chave nos ajustes, ligada por padrão). Ao voltar, desliga a VPN que ele ligou.
- Tela de ajustes no visual do MUSIX, com atalho no ícone do app.
