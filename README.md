# musix-android

App Android do MUSIX: mostra o cliente web do seu servidor MUSIX e cuida da conexão (casa ou VPN).

## Instalar
1. Baixe o `.apk` do [último Release](https://github.com/app-musix/musix-android/releases/latest).
2. Abra o arquivo no aparelho e permita instalar de fontes desconhecidas, se pedir.
3. Abra o MUSIX, digite o endereço de casa e o da VPN (Tailscale) nos ajustes. Eles ficam só no aparelho.

Requer Android 13 ou mais novo.

## Conexão automática
Quando o endereço de casa deixa de responder, o app liga o Tailscale e usa o endereço da VPN; sem Wi-Fi, liga também o Bluetooth. Só age com o MUSIX aberto e só desliga a VPN que ele mesmo ligou. Dá para desligar nos ajustes.

## Desenvolver
JDK 17 e Android SDK 35. Veja `CLAUDE.md` para o mapa do código e as regras do repositório.
