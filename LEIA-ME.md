# Saquá Launcher para Mi Box S (3ª geração)

Launcher leve para Google TV / Android TV com fundo tecnológico animado, relógio, clima,
favoritos grandes e uma barra de apps. Sem anúncios e sem recomendações.

**O que ele tem**
- **Tela inicial**: relógio, data, saudação, clima (Open-Meteo, grátis) com previsão por hora,
  favoritos que crescem e brilham ao focar, e uma barra com os outros apps.
- **Otimizar**: mostra o uso da RAM, limpa a memória (encerra apps em segundo plano), limpa o cache do launcher,
  muda a velocidade das animações do sistema, liga o modo leve e tem atalhos para Armazenamento, Apps e
  Opções do desenvolvedor.
- **Tela**: filtro para escurecer a tela e filtro de luz azul (valem para o sistema todo), além de atalhos para
  resolução, HDR, cor e protetor de tela.
- **Ajustes**: editar favoritos, cor de destaque, cidade do clima e modo leve.
- **Todos os apps**: grade com todos os apps instalados e um modo para editar os favoritos.

> Sobre brilho e contraste: a Mi Box manda a imagem por HDMI, então o brilho e o contraste de verdade
> são da TV (menu Imagem, no controle da TV). Nenhum app consegue mudar isso sem root. O launcher tem
> filtros por software (escurecer e tom quente) e atalhos para os ajustes de vídeo da Mi Box.

---

## 1. Gerar o APK (sem instalar nada)

1. Crie uma conta grátis no **github.com**.
2. Clique em **New repository**, dê um nome (ex.: `tech-launcher`) e crie.
3. Na página do repositório, clique em **uploading an existing file** e arraste **todo o conteúdo**
   desta pasta (incluindo a pasta `.github`, `gradle`, `app` e os arquivos `gradlew`).
   Clique em **Commit changes**.
   - Dica: se o navegador não mostrar a pasta `.github` (é oculta), crie o arquivo pelo site em
     **Add file → Create new file**, com o nome `.github/workflows/build.yml`, e cole o conteúdo dele.
4. Abra a aba **Actions**. A compilação "Gerar APK" roda sozinha (leva uns 5 minutos).
5. Quando ficar verde, clique nela e baixe **TechLauncher-APK** lá embaixo. Dentro do zip está o
   `app-release.apk`.

Se a compilação der erro (fica vermelha), copie a mensagem de erro e me mande que eu corrijo.

**Alternativa:** abra esta pasta no Android Studio e use *Build → Build APK(s)*.

## 2. Instalar na Mi Box

Escolha um jeito:
- **Pelo celular**: instale o app *Send Files to TV* no celular e na TV e envie o APK. Na TV, abra o arquivo
  e permita instalar apps desconhecidos quando pedir.
- **Pelo computador (ADB)**: `adb install app-release.apk`

## 3. Ativar o ADB (uma vez)

1. Na TV: **Configurações → Sistema → Sobre → Build do SO do Android TV**. Clique 7 vezes até aparecer
   "Você agora é um desenvolvedor".
2. **Configurações → Sistema → Opções do desenvolvedor**: ative a **Depuração USB** (e a depuração pela rede, se aparecer).
3. Descubra o IP da TV em **Configurações → Rede e Internet → (sua rede)**.
4. No computador, com o [Platform Tools](https://developer.android.com/tools/releases/platform-tools) instalado:
   ```
   adb connect IP-DA-TV:5555
   ```
   Aceite a autorização que aparece na TV.

## 4. Liberar os recursos extras (comandos ADB)

```
# Velocidade das animações pelo launcher
adb shell pm grant com.techlauncher.tv android.permission.WRITE_SECURE_SETTINGS

# Filtros de tela (escurecer / luz azul)
adb shell appops set com.techlauncher.tv SYSTEM_ALERT_WINDOW allow
```

## 5. Usar como tela inicial (tirar o Google TV)

No Google TV, o botão Home só abre o Tech Launcher depois de desativar o launcher original:

```
adb shell pm disable-user --user 0 com.google.android.apps.tv.launcherx
adb shell pm disable-user --user 0 com.google.android.tungsten.setupwraith
```

Aperte Home: o Tech Launcher abre. Isso também acaba com as recomendações e os anúncios.

**Para voltar ao normal** (se algo der errado ou se quiser desinstalar):
```
adb shell pm enable com.google.android.apps.tv.launcherx
adb shell pm enable com.google.android.tungsten.setupwraith
```

> Teste o Tech Launcher abrindo pela lista de apps **antes** de desativar o launcher original.
> Esses comandos não apagam nada: só desativam, e dá pra reativar a qualquer momento.

## Dicas extras de velocidade (opcional, via ADB)

Ver quais apps de fábrica estão instalados:
```
adb shell pm list packages
```
Desativar um app que você não usa (reversível com `pm enable NOME`):
```
adb shell pm disable-user --user 0 NOME.DO.PACOTE
```
Não desative pacotes que você não reconhece: alguns são necessários para o sistema funcionar.

## Mapear os botões do controle (versão 1.3+)

1. No app de ADB (que já roda dentro da TV, sem `adb shell`), rode um de cada vez:
   ```
   settings put secure enabled_accessibility_services com.techlauncher.tv/com.techlauncher.tv.KeyMapService
   settings put secure accessibility_enabled 1
   ```
2. No launcher: **Ajustes → Mapear botões do controle → + Mapear novo botão**, aperte o botão no controle
   e escolha a ação para o **toque rápido** e para **segurar**.

Para desligar o mapeamento de vez:
```
settings put secure enabled_accessibility_services ""
```

## Versão 1.4: atualização automática

O workflow publica cada APK como uma *release* do GitHub. O launcher verifica a cada 12 horas e mostra o botão
**Atualizar** no topo. Para funcionar:
1. O repositório precisa ser **público** (Settings → General → Danger Zone → Change visibility).
2. Libere a instalação uma vez, no app de ADB:
   ```
   appops set com.techlauncher.tv REQUEST_INSTALL_PACKAGES allow
   ```

Fotos para o papel de parede: envie para a pasta Download da TV e libere:
```
pm grant com.techlauncher.tv android.permission.READ_MEDIA_IMAGES
```

## Versão 1.5: configuração com um comando só + backup automático

Depois de instalar (ou reinstalar), cole esta linha no app de ADB:
```
pm grant com.techlauncher.tv android.permission.WRITE_SECURE_SETTINGS; appops set com.techlauncher.tv ACCESS_RESTRICTED_SETTINGS allow; appops set com.techlauncher.tv SYSTEM_ALERT_WINDOW allow; appops set com.techlauncher.tv REQUEST_INSTALL_PACKAGES allow; appops set com.techlauncher.tv MANAGE_EXTERNAL_STORAGE allow; pm grant com.techlauncher.tv android.permission.READ_MEDIA_IMAGES
```
O launcher liga sozinho o mapeamento dos botões e, se existir backup na pasta `TechLauncher` da TV,
restaura favoritos, mapeamentos, papel de parede e ajustes.
