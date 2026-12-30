# OndaPod

OndaPod é um reprodutor de podcasts para Android 6.0 ou posterior. É um fork independente do [AntennaPod](https://github.com/AntennaPod/AntennaPod), sem vínculos oficiais com o AntennaPod ou o iVoox.

## Instalar

Abre [Releases](https://github.com/dubidasfp-cyber/OndaPod/releases), escolhe a versom e descarrega o APK. OndaPod instala-se em separado. Para levar as tuas subscriçons, exporta um OPML na aplicaçom anterior e importa-o no OndaPod. O OPML nom inclui o histórico de escuita.

## Escuitar e transferir

Escolhe um episódio e usa os botons habituais de reproduçom ou transferência. Quando um RSS público do iVoox redirige a um fragmento reconhecido, OndaPod procura um MP3 público maior para o mesmo episódio. Podes escuitar sem descarregar previamente o ficheiro inteiro. Se já tinhas descarregado o fragmento, elimina essa descarga antes de repetir.

A disponibilidade depende do iVoox. A comparaçom de tamanhos nom garante que o áudio esteja completo. Os feeds com credenciais ficam fora desta verificaçom. A consulta adicional contacta o iVoox e pode seguir redireçons aos seus servidores de áudio. OndaPod nom distribui episódios.

## Código e suporte

The first beta is based on [AntennaPod 2d92659](https://github.com/AntennaPod/AntennaPod/commit/2d9265905889aa49191478af89dc3a22fec03b49). Changes made on 2026-12-30 include public iVoox audio selection, streaming cache separation, download range validation, tests, branding, package ID and support links.

Build with JDK 21, Android SDK 36 and the included Gradle wrapper. Run `./gradlew :app:assembleFreeDebug` for development or `./gradlew :app:assembleFreeRelease` for an unsigned release to sign with your own Android key. Run `./gradlew :net:common:testFreeDebugUnitTest :net:download:service:testFreeDebugUnitTest :playback:service:testFreeDebugUnitTest` to test the affected modules.

Report OndaPod issues [here](https://github.com/dubidasfp-cyber/OndaPod/issues). Include the app version and a public episode link. Keep private feed URLs and credentials out of reports.

Copyright © [AntennaPod contributors](CONTRIBUTORS.md). OndaPod modifications © 2026 dubidasfp-cyber. Distributed under [GNU GPL v3](LICENSE). Original notices and third-party licenses remain applicable.
