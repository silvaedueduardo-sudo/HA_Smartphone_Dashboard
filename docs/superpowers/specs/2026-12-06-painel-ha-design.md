# Painel HA — app de painel para Home Assistant (desenho)

Data: 2026-12-06 · Dono: Eduardo Silva

## 1. Intenção e porquê

Uma app Android própria, mais leve que o Fully Kiosk, para transformar telemóveis antigos em painéis de parede do Home Assistant. O que move o projeto é **controlo total e personalização sem limites**: nada de licenças, opções fechadas ou funcionalidades de que não precisa. A app tem de ser pequena, previsível e fácil de mudar.

Dispositivos alvo:
- ZTE Blade A512 — Android 6.0.1, arm64, WebView 95.
- Samsung Galaxy J5 2016 (SM-J510FN) — Android 7.1.1, armeabi-v7a, WebView 119.

Ambos já têm debloat feito e acesso por adb a partir do PC do Eduardo.

## 2. Objetivos

1. Mostrar uma página do HA (o dashboard `lovelace/painel`) em ecrã inteiro, sem barras do Android.
2. Ecrã sempre ligado nas horas de uso.
3. Brilho automático a partir do **sensor de luz do próprio telemóvel**, com curva configurável e transições suaves.
4. **Horário** para desligar e voltar a ligar o ecrã.
5. **Anti-queima**: deslocar o conteúdo uns píxeis de tempos a tempos.
6. Toda a configuração vem de **um ficheiro JSON alojado no Home Assistant** (opção B), relido periodicamente. Cada funcionalidade tem o seu interruptor.
7. Arrancar sozinha quando o telemóvel liga, e recuperar sozinha de falhas (sem rede, HA reiniciado, página bloqueada).
8. Estar preparada para crescer para a opção C (ligação ao HA nos dois sentidos) sem ser reescrita.

## 3. Fora do âmbito (não-objetivos)

- Ligação ao HA nos dois sentidos (opção C): enviar sensores ao HA ou receber comandos dele. Fica para uma fase seguinte; o desenho deixa-lhe lugar (secção 9).
- Deteção de movimento pela câmara ou pelo microfone.
- Gestão remota tipo nuvem, várias páginas em rotação, leitor de vídeo, screensaver com imagens.
- Publicação na Play Store. A app é instalada por adb (sideload).
- Bloqueio absoluto do telemóvel ("device owner"). O bloqueio é o de uma app definida como ecrã principal (secção 5.6).

## 4. Anti-objetivos (falharia mesmo "a funcionar")

- Ecrã que pisca ou brilho que salta visivelmente com pequenas variações de luz.
- Movimento anti-queima que se nota ou incomoda a ler.
- Painel que fica preso num ecrã de erro e precisa de alguém para recuperar.
- Configuração que obriga a mexer no telemóvel para alterações normais.
- App que gasta bateria ou aquece o telemóvel de forma visível.

## 5. Comportamento

### 5.1 Página
- Uma única WebView em ecrã inteiro (modo imersivo: sem barra de estado nem de navegação).
- O login do HA fica guardado (cookies e armazenamento local persistentes), como num browser normal.
- Tráfego HTTP simples permitido (o HA está em `http://192.168.1.134:8123`).
- Se a página não carregar (sem rede, HA em baixo): mostra um ecrã simples "Sem ligação ao Home Assistant — a tentar de novo em Xs" e volta a tentar sozinha, com intervalos crescentes até 60 s. Ao recuperar a rede, recarrega de imediato.
- Recarregamento periódico opcional (por defeito, a cada 12 h), porque os dashboards do HA acumulam memória ao fim de dias.

### 5.1.1 Conta do HA só de visualização
- O painel faz login no HA com uma **conta própria, sem permissões de administrador**, criada pelo Eduardo. Com essa conta, o painel pode carregar em botões (desligar uma tomada, ligar o cilindro), mas não pode editar dashboards nem mexer nas definições do HA.
- A app não guarda nem conhece a palavra-passe: o login é feito uma vez, na página do HA dentro da app, e fica memorizado pela própria página.

### 5.1.2 Modo escuro
- Campo `tema` no ficheiro: `"escuro"`, `"claro"` ou `"auto"`. Em `"auto"`, a app usa o sensor de luz: escuro abaixo de 15 lux, claro acima de 30 lux, sem mudar entre os dois (para não alternar). Sem sensor de luz, `"auto"` fica claro. (Decisão do Claude: escuro "no período desligado" nunca se veria, porque nesse período o ecrã está apagado.)
- No dashboard do HA, o tema é aplicado pela preferência de tema que o próprio HA guarda no browser (a mesma que se escolhe no Perfil do HA, em "este dispositivo"). A app escreve essa preferência antes de carregar a página e recarrega-a quando o tema muda.
- Os ecrãs da própria app (erro de ligação, menu, diagnóstico) seguem o mesmo tema.

### 5.2 Ecrã sempre ligado ou apagar sem toques
- `apagar_apos_segundos: 0` (por defeito): enquanto está "ligado", a app impede o ecrã de apagar.
- `apagar_apos_segundos: N`: o ecrã apaga ao fim de N segundos sem toques. Volta a ligar com um aceno (5.7), com o botão de ligar ou, no ecrã preto sem administrador, com um toque.
- A rede Wi-Fi mantém-se ativa com o ecrã apagado, para o painel voltar logo atualizado.
- (Alterado a 2026-12-06 a pedido do Eduardo: substitui `sempre_ligado` + `desligar_sem_toque_minutos`.)

### 5.3 Brilho automático
- Lê o sensor de luz (lux) do telemóvel.
- Converte lux em brilho com uma **curva de pontos** definida no ficheiro, por exemplo `[[0,5],[10,15],[100,40],[500,80],[2000,100]]` (lux, % de brilho), com interpolação entre pontos.
- Suavização: média das leituras dos últimos segundos e passo máximo por segundo, para não haver saltos. Pequenas variações (abaixo de um limiar) são ignoradas.
- O brilho é aplicado só à janela da app; não altera as definições do Android.
- Se o telemóvel não tiver sensor de luz, usa um brilho fixo do ficheiro.

### 5.4 Horário
- Lista de períodos em que o ecrã deve estar desligado (por exemplo `23:30→07:00`), com dias da semana opcionais.
- Desligar é **real** (luz de fundo apagada), através da função de bloqueio de ecrã do Android. Exige que a app seja autorizada como "administrador do dispositivo", uma vez, no telemóvel.
- Ligar à hora marcada: a app acorda o ecrã sozinha e volta ao painel.
- O bloqueio do Android ("deslizar para desbloquear") tem de estar desativado no telemóvel, para o ecrã acordar direto no painel. A app verifica isto e avisa no ecrã de diagnóstico.
- Durante o período desligado, carregar no botão de ligar mostra o painel; volta a apagar ao fim de N minutos sem toques (configurável).

### 5.5 Estado do ecrã forçado
- Campo `ecra` no ficheiro: `"auto"` (segue o horário), `"ligado"` ou `"desligado"`. Aplica-se na próxima leitura do ficheiro (até 1 min).

### 5.6 Anti-queima
- Desloca todo o conteúdo em X/Y por um ciclo de posições dentro de ±N píxeis (por defeito 8 px), a cada M minutos (por defeito 2). O movimento é de 1–2 px por passo, para não se notar.
- Opcional: ao entrar no período "desligado" não é preciso; ao ligar, recomeça.

### 5.7 Proximidade (opcional, desligada por defeito)
- `modo: "acenar"` (por defeito): passar a mão por cima do sensor (tapar e destapar em menos de 1,5 s) alterna o ecrã: se está apagado, liga; se está ligado, apaga. Um ecrã ligado por aceno durante o período desligado do horário, ou com `sempre_ligado: false`, volta a apagar ao fim do tempo sem toques. Um ecrã apagado por aceno fica apagado até ao próximo aceno, toque no botão de ligar, ou mudança de período do horário.
- `modo: "tapado"`: enquanto o sensor estiver tapado, o ecrã fica desligado; ao destapar, liga (salvo se o horário ou o tempo sem toques disserem que está desligado). É o comportamento do telemóvel nas chamadas.
- Para o sensor continuar a responder com o ecrã apagado, a app mantém o processador acordado enquanto a proximidade estiver ativa. Com o telemóvel sempre na corrente, o gasto é aceitável.

### 5.8 Arranque e modo quiosque
- A app regista-se como **ecrã principal (launcher)**. Definida assim, arranca quando o telemóvel liga, e o botão "home" volta sempre a ela.
- Sair do painel: **toque longo de 5 s no canto superior esquerdo** → pede o PIN do ficheiro → abre o menu local (secção 6.3).

## 6. Configuração

### 6.1 Onde vive
- Ficheiro `/config/www/painel/config.json` no HA, servido em `http://192.168.1.134:8123/local/painel/config.json`. Edita-se no File editor do HA.
- Nota: `/local` não pede login. Qualquer pessoa na rede local que saiba o endereço pode lê-lo. Por isso o ficheiro não deve ter palavras-passe nem tokens.
- A app relê o ficheiro a cada 60 s (configurável) e guarda localmente a última versão válida, para funcionar se o HA estiver em baixo.
- JSON inválido ou campos com erro: a app mantém a última configuração válida e mostra o problema no ecrã de diagnóstico. Nunca fica sem configuração.

### 6.2 Formato (exemplo, com valores por defeito)
```json
{
  "versao": 1,
  "url": "http://192.168.1.134:8123/lovelace/painel",
  "ecra": "auto",
  "tema": "escuro",
  "recarregar_horas": 12,
  "brilho": {
    "automatico": true,
    "curva": [[0, 5], [10, 15], [100, 40], [500, 80], [2000, 100]],
    "fixo": 60
  },
  "horario": {
    "ativo": true,
    "desligado": [{ "de": "23:30", "ate": "07:00", "dias": "todos" }],
    "acordar_toque_minutos": 2
  },
  "anti_queima": { "ativo": true, "pixeis": 8, "minutos": 2 },
  "sempre_ligado": true,
  "desligar_sem_toque_minutos": 5,
  "proximidade": { "ativo": false, "modo": "acenar" },
  "pin": "1234",
  "dispositivos": {
    "ZTE BLADE A512": { "brilho": { "curva": [[0, 8], [100, 45], [1000, 100]] } },
    "SM-J510FN": {}
  }
}
```
- `dispositivos`: sobreposições por telemóvel, identificado pelo nome do modelo (`ro.product.model`). O que estiver lá sobrepõe-se ao bloco geral.
- Campos em falta usam os valores por defeito acima.

### 6.3 Menu local (no telemóvel)
Secção "Neste telemóvel" (pedido do Eduardo, 2026-12-06): proximidade (desligada / acenar / tapado) e apagar após X segundos sem toques. Estas escolhas ficam guardadas no telemóvel e mandam por cima do config.json (ordem: geral → dispositivo → telemóvel); "Repor valores do ficheiro" apaga-as.

Resto do menu:
- endereço do ficheiro de configuração (para o primeiro arranque ou se o IP do HA mudar);
- botão "recarregar configuração";
- ecrã de diagnóstico: versão da app, última leitura do ficheiro e erros, lux atual e brilho aplicado, estado do horário, administrador ativo ou não, bloqueio do Android ativo ou não;
- "sair do modo painel" (abre as Definições do Android);
- "remover administrador" (necessário antes de desinstalar a app, porque o Android não deixa desinstalar um administrador ativo).

### 6.4 Painel da bateria (v0.4.0)

Para abrir, arrasta-se o dedo da borda direita (28 dp, no terço do meio da altura) para dentro, pelo menos 15 % da
largura. Esse toque não chega ao dashboard.

O painel aparece ao centro, escuro, e mostra:
- a percentagem e o estado (a carregar com a origem / a descarregar / cheia);
- a corrente em mA;
- o tempo até cheia ou até acabar;
- a temperatura (aviso a partir de 45 °C), a tensão e a capacidade.

A corrente vem de `BATTERY_PROPERTY_CURRENT_NOW`, ou em alternativa de `/sys/class/power_supply/battery/current_now`.
Valores acima de 10 000 são tratados como µA. Se for 0 ou indisponível, aparece "—".

A capacidade vem do PowerProfile (valor de fábrica). Se não estiver disponível, calcula-se a partir de CHARGE_COUNTER e
da percentagem.

A estimativa usa a corrente e a capacidade. Se não houver corrente, usa a velocidade da percentagem numa janela de
30 min, com pelo menos 5 min de dados e alguma variação; até lá, aparece "a calcular…".

O painel fecha com um toque fora, com um arrasto para a direita, ou ao fim de `bateria.fechar_apos_segundos`
(15 s por defeito; mínimo 3).

## 7. Restrições técnicas

- Android mínimo 6.0 (API 23). Deve funcionar também no 7.1.
- Usa a WebView do sistema (95 no ZTE, 119 no J5). Nada de motor de browser embutido.
- Instalação por `adb install -r`; atualizações iguais. Assinatura fixa (a mesma chave em todas as versões), senão o Android recusa atualizar por cima. A chave é gerada uma vez e guardada como segredo do repositório GitHub, com uma cópia de segurança fora do GitHub. Perder a chave obriga a desinstalar e reinstalar a app, e perde-se o login do HA guardado.
- Horários com alarmes exatos que funcionam com o telemóvel em repouso (`setExactAndAllowWhileIdle`); hora local do telemóvel.
- A leitura do ficheiro de configuração ignora caches (parâmetro de tempo no endereço), para as alterações chegarem sempre.
- Compilação no GitHub Actions, no repositório `silvaedueduardo-sudo/HA_Smartphone_Dashboard` (público). Cada alteração gera um APK descarregável. Por ser público, o repositório nunca contém o `config.json` real, PINs nem tokens; a chave de assinatura fica só nos segredos do GitHub, que não são públicos.
- O ficheiro de configuração em `/local` é aceite sem login (decisão do Eduardo, 2026-12-06).
- Sem bibliotecas pesadas. App pequena (alvo: menos de 5 MB).
- Nenhum dado sai da rede local.

## 8. Abordagens consideradas

| Abordagem | Prós | Contras | Decisão |
|:--|:--|:--|:--|
| **App nativa (Java), compilada no GitHub** | Controlo total; código e histórico no GitHub do Eduardo; cada alteração gera APK automaticamente | Precisa de conta GitHub ligada ao Claude | **Escolhida** |
| App nativa compilada no PC (Android Studio) | Sem GitHub | Vários GB de instalação; cada alteração obriga o Eduardo a compilar | Rejeitada |
| Manter o Fully Kiosk PLUS | Pronto já | Fechado, licença, não é "dele" | Rejeitada (contra o porquê) |
| FreeKiosk (open source) | Grátis | Exige Android 8+; nenhum dos telemóveis serve | Rejeitada |

Configuração: **ficheiro no HA (opção B)**, escolhida pelo Eduardo, preparada para crescer para a C.

## 9. Preparação para a opção C (fase seguinte)

Para ligar ao HA nos dois sentidos sem reescrever nada:
- os estados internos (lux, brilho, ecrã ligado ou desligado, bateria, versão) ficam já num único sítio da app;
- as ações (ligar ou desligar o ecrã, recarregar, mudar o URL) ficam já como funções isoladas, que hoje são chamadas pelo horário e pelo ficheiro e amanhã podem ser chamadas pelo HA.

O meio de ligação (servidor HTTP local na app, MQTT ou webhook do HA) decide-se nessa fase.

## 10. Decisões tomadas por mim (Claude), a rever

- Nome da app "Painel HA" e ficheiro em `/config/www/painel/config.json`.
- Releitura do ficheiro a cada 60 s; recarregar a página a cada 12 h.
- Desligar por horário = luz apagada a sério (administrador do dispositivo), não um ecrã preto.
- Saída do painel com toque longo de 5 s no canto superior esquerdo + PIN.
- Identificação de cada telemóvel pelo nome do modelo.
- Proximidade incluída, mas desligada por defeito.
- Anti-queima por defeito: ±8 px, a cada 2 min.

## 11. Deixado a quem programa

- Linguagem: Java (decisão do Claude: permite correr os testes da lógica fora do Android, sem as ferramentas de Kotlin).
- Estrutura interna do código, nomes de classes, ritmo de leitura dos sensores.
- Algoritmo exato de suavização do brilho (dentro dos limites da secção 5.3).
- Aspeto do ecrã de erro e do menu local (simples e legível).
- Versão do SDK alvo, desde que instale e funcione em Android 6 e 7 por adb.
- Confirmar, na versão do HA em uso (2026.9), a chave exata onde o HA guarda a preferência de tema no browser. Se não for possível escrevê-la de forma fiável, o recurso é escolher "Escuro" no Perfil da conta do painel, uma vez, e o campo `tema` passa a afetar só os ecrãs da app.
