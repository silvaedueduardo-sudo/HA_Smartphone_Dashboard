# Painel HA

App Android para transformar telemóveis antigos em painéis de parede do Home Assistant.
Mostra um dashboard em ecrã inteiro, ajusta o brilho pelo sensor de luz do telemóvel,
liga e desliga o ecrã por horário ou com um aceno, protege o ecrã contra marcas
(anti-queima) e lê toda a configuração de um ficheiro guardado no Home Assistant.

Funciona em Android 6 ou superior (testado: ZTE Blade A512 e Samsung Galaxy J5 2016).

## 1. Instalar

1. Descarregar o APK mais recente:
   https://github.com/silvaedueduardo-sudo/HA_Smartphone_Dashboard/releases/download/latest/painel-ha.apk
2. Com o telemóvel ligado por USB e a depuração USB ativa:
   ```
   adb install -r painel-ha.apk
   ```
   Para atualizar, o mesmo comando.
3. Carregar no botão "home" e escolher **Painel HA** como app principal, **Sempre**.
4. Na primeira vez, fazer login no Home Assistant dentro do painel (ver ponto 3). Fica memorizado.

## 2. Preparar o telemóvel

- **Bloqueio do ecrã:** Definições → Ecrã de bloqueio → **Nenhum**. Sem isto, quando o ecrã
  volta a ligar aparece o bloqueio do Android em vez do painel.
- **Administrador do dispositivo** (para o horário apagar o ecrã a sério): no menu do painel,
  "Ativar administrador" e aceitar. Sem administrador, nas horas "desligado" o ecrã fica
  só preto, com o brilho no mínimo.
- **Brilho automático do Android:** pode ficar como estiver; a app controla o brilho dela.

## 3. Conta do Home Assistant para o painel

Criar no HA um utilizador próprio para o painel, **sem ser administrador**
(Definições → Pessoas → Utilizadores → Adicionar, sem "Administrador").
Com essa conta o painel pode carregar em botões (tomadas, cilindro, AC), mas não pode
editar dashboards nem mexer nas definições do HA.

## 4. Ficheiro de configuração

Criar no Home Assistant o ficheiro `/config/www/painel/config.json`
(com o File editor). A app lê-o de `http://192.168.1.134:8123/local/painel/config.json`
a cada minuto: as alterações chegam sozinhas, sem tocar no telemóvel.

> `/local` não pede login: qualquer pessoa na rede local que saiba o endereço consegue
> ler o ficheiro. Não ponha lá palavras-passe nem tokens.

Exemplo completo: [`docs/config.example.json`](docs/config.example.json). Pode ter só os
campos que quer mudar; os outros ficam com o valor por defeito.

| Campo | Defeito | O que faz |
|:--|:--|:--|
| `url` | `http://192.168.1.134:8123/lovelace/painel` | Página do HA que o painel mostra |
| `ecra` | `"auto"` | `"auto"` segue o horário; `"ligado"` ou `"desligado"` forçam |
| `tema` | `"escuro"` | `"escuro"`, `"claro"` ou `"auto"` (escuro quando a sala está às escuras: abaixo de 15 lux; claro acima de 30 lux) |
| `recarregar_horas` | `12` | Recarrega a página de X em X horas (`0` = nunca) |
| `releitura_segundos` | `60` | De quanto em quanto tempo relê este ficheiro (mínimo 10) |
| `apagar_apos_segundos` | `0` | Apaga o ecrã ao fim de X segundos sem toques; `0` = nunca (sempre ligado). Volta a ligar com um aceno, um toque (ecrã preto) ou o botão de ligar |
| `brilho.automatico` | `true` | Usa o sensor de luz; sem sensor ou com `false` usa `brilho.fixo` |
| `brilho.curva` | `[[0,5],[10,15],[100,40],[500,80],[2000,100]]` | Pontos `[lux, %]`, lux crescente, % de 0 a 100 |
| `brilho.fixo` | `60` | Brilho (%) quando não é automático |
| `horario.ativo` | `true` | Liga/desliga o horário |
| `horario.desligado` | `[{"de":"23:30","ate":"07:00","dias":"todos"}]` | Períodos com o ecrã desligado; `dias` = `"todos"` ou lista `["seg","ter","qua","qui","sex","sab","dom"]`. Um período que passa da meia-noite pertence ao dia em que começa |
| `horario.acordar_toque_minutos` | `2` | Se ligar o ecrã (botão ou aceno) num período desligado, volta a apagar ao fim de X minutos sem toques |
| `anti_queima.ativo` | `true` | Desloca o conteúdo uns píxeis de tempos a tempos |
| `anti_queima.pixeis` | `8` | Deslocamento máximo |
| `anti_queima.minutos` | `2` | Intervalo entre deslocamentos (1 px de cada vez) |
| `proximidade.ativo` | `false` | Usa o sensor de proximidade |
| `proximidade.modo` | `"acenar"` | `"acenar"`: passar a mão (menos de 1,5 s) liga/desliga o ecrã. `"tapado"`: apagado enquanto o sensor estiver tapado |
| `movimento.ativo` | `false` | Liga o ecrã quando a câmara da frente vê movimento; precisa de `apagar_apos_segundos` maior que 0 e da permissão da câmara |
| `movimento.sensibilidade` | `"media"` | `"baixa"`, `"media"` ou `"alta"` |
| `bateria.fechar_apos_segundos` | `15` | O painel da bateria fecha sozinho ao fim de X segundos (mínimo 3) |
| `pin` | `"1234"` | PIN para abrir o menu do painel |
| `dispositivos` | — | Afinações por telemóvel, pelo nome do modelo (ex. `"ZTE BLADE A512"`, `"SM-J510FN"`). O que estiver lá sobrepõe-se ao resto |

Se o ficheiro tiver um erro, a app continua com a última configuração válida e mostra o
erro no diagnóstico.

## 5. Menu do painel

Manter o dedo **5 segundos no canto superior esquerdo** e introduzir o PIN.

Secção **Neste telemóvel**: proximidade (desligada / acenar / tapado) e apagar o ecrã após
X segundos sem toques. O que se escolhe aqui manda nesse telemóvel, por cima do
`config.json`; "Repor valores do ficheiro" volta a deixar o ficheiro mandar.

Resto do menu:
endereço do ficheiro de configuração, recarregar, administrador, sair do modo painel,
e o diagnóstico (lux, brilho, estado do ecrã, erros da configuração, administrador,
bloqueio do Android).

## 6. Desinstalar

1. Menu do painel → **Remover administrador** (o Android não deixa desinstalar antes).
2. `adb uninstall pt.eduardo.painelha`

## Para quem programa

- Lógica pura em `app/src/main/java/pt/eduardo/painelha/core` (sem Android), testada com
  `tools/run-core-tests.sh` (sem rede) ou `./gradlew testReleaseUnitTest`.
- Camada Android em `app/src/main/java/pt/eduardo/painelha/app`.
- O GitHub Actions compila, testa, assina e publica o APK em cada push.
  Segredos necessários: `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.
- Desenho: `docs/superpowers/specs/2026-12-06-painel-ha-design.md`.

## Painel da bateria

Arrasta o dedo da borda direita (a meio do ecrã) para o centro. Aparecem:

- a percentagem e o estado: a carregar, a descarregar ou cheia;
- a corrente em mA, se o telemóvel a informar;
- o tempo estimado até cheia ou até acabar;
- a temperatura, a tensão e a capacidade.

Para fechar, toca fora do painel ou arrasta-o para a direita. Também fecha sozinho.

A estimativa usa a corrente e a capacidade da bateria. Se o telemóvel não der a corrente, a app usa a velocidade a que a
percentagem mudou nos últimos 30 minutos. Nesse caso mostra "a calcular…" nos primeiros minutos.

## Ligar o ecrã com movimento

No menu, em **Neste telemóvel**, marca "Ligar o ecrã quando alguém passa", guarda e aceita a permissão da câmara.
O ecrã apaga-se depois de X segundos sem toques nem movimento e volta a ligar quando alguém passa.

- As imagens não são guardadas nem enviadas: a app só compara o brilho de 16x12 quadrados, cerca de 3 vezes por segundo.
- Às escuras a câmara não vê; usa um toque no botão de ligar ou o aceno.
- Se apagares o ecrã à mão, só volta a ligar depois de a sala estar parada 30 segundos e alguém voltar a passar.
- Não liga durante o horário desligado. A câmara pausa se a bateria chegar aos 45 °C.
- O **Diagnóstico** mostra ao vivo há quantos segundos viu movimento.
