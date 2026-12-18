# PsicoPDG • Android

Aplicativo nativo em Java 17 para Android 8.0 ou superior. Usa a mesma [API Spring](https://github.com/samukaoliveira/psicoPDG-api) e os mesmos registros da [web](https://github.com/samukaoliveira/psicoPDG-front). Requer conexão com o servidor. Somente a origem do servidor é guardada nas preferências. Login, cookie, pacientes e histórico ficam em memória durante o uso.

## Instalação para teste

- Abra o projeto no Android Studio com JDK 17 e SDK 35. No terminal, rode `./gradlew testDebugUnitTest assembleDebug lintDebug`. No Windows use gradlew.bat. O APK fica em app/build/outputs/apk/debug/app-debug.apk. O GitHub Actions também disponibiliza o artefato PsicoPDG-debug.
- Com o consultório publicado, digite a origem HTTPS, sem /api, e use o usuário e a senha configurados na API. Verifique o domínio antes de entrar.
- Para testar com o [Compose local](https://github.com/samukaoliveira/psicoPDG-api#teste-local-com-docker-compose), use a versão debug, conecte o aparelho por USB com depuração ativada e execute `adb reverse tcp:8088 tcp:8088`. Digite `http://127.0.0.1:8088` no app. No emulador, use `http://10.0.2.2:8088`. Para a API local isolada, troque 8088 por 8080. Use COOKIE_SECURE=false apenas nesse ambiente.
- O build de produção exige HTTPS. A assinatura debug é para testes. Ao mudar entre builds assinados por chaves debug diferentes pode ser necessário desinstalar o APK anterior.

## Uso

Em Pacientes, cadastre o paciente e o responsável ou consulte o histórico. Em Agenda, escolha data, horário e modalidade. A anamnese inicial é reservada ao responsável. Cada pacote cria quatro sessões semanais. Abra a sessão para registrar evolução, falta, confirmação, realização ou cancelamento. Salve antes de sair do formulário. O Financeiro permite alterar a forma de pagamento e registrar a baixa única do pacote. Toque em Atualizar para buscar mudanças feitas na web.

O CI executa testes, build, lint e upload de APK. Para ativar o SonarQube, configure SONAR_TOKEN, SONAR_HOST_URL e opcionalmente a variável SONAR_PROJECT_KEY. O projeto usa psicopdg-mobile por padrão.
