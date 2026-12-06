# NEXUS Browser 1.0.0

Navegador independente para Android, visual preto e verde. Java nativo, um Android WebView, Google Brasil como buscador padrão, AdBlock local, favoritos e downloads. Sem root, Shizuku, servidor próprio, serviços permanentes ou anúncios próprios.

## Compilar
Actions → Build Nexus Browser APK → Run workflow. Após sucesso, baixe Nexus-Browser-1.0.0 em Artifacts e extraia app-debug.apk. Java 17, Gradle 8.7, AGP 8.5.2, SDK 34, minSdk 26. APK de debug: a chave pode variar entre compilações e exigir reinstalação.

## Limitações
HTTPS obrigatório, uma aba, cookies de terceiros bloqueados, Safe Browsing ativo, erros de certificado rejeitados. O filtro local por domínio não bloqueia todos os anúncios, especialmente anúncios do próprio site e de vídeo. Downloads sem cookies de login. Não há modo anônimo, uploads de arquivos, acesso à câmera, microfone ou localização. Alguns sites e logins podem não funcionar em WebView. Mantenha o WebView atualizado. Não há garantia de redução de RAM. Nenhuma alteração nas configurações do aparelho ou no Nexus Performance. Não afiliado ao Google.

## Testes
bash tests/run.sh verifica pesquisa, URLs e filtro. A compilação Android e teste em aparelho precisam ser confirmados.
