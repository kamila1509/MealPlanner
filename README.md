<p align="center">
  <img src="docs/images/app-icon.png" width="120" alt="MealPlanner icon" />
</p>

<h1 align="center">MealPlanner</h1>

<p align="center">
  App Android para planificar comidas semanales, generar listas de la compra y descubrir recetas nuevas con IA.
</p>

---

## Funcionalidades

- 🍽️ **Recetario personal** — crea, edita y elimina recetas con ingredientes, cantidades, pasos de preparación, tiempo estimado y categoría (desayuno, almuerzo, cena, snack, postre).
- 📅 **Plan semanal de comidas** — asigna recetas a almuerzo/cena de cada día de la semana, navega entre semanas y rellena espacios vacíos automáticamente al azar.
- 🛒 **Lista de la compra automática** — se genera consolidando los ingredientes de todas las recetas planificadas para la semana, agrupados por categoría de supermercado (verduras, frutas, carnes, lácteos, congelados, despensa, condimentos, bebidas).
- 💰 **Comparador de precios Mercadona** — estima el coste de tu lista de la compra buscando los productos equivalentes en el catálogo de Mercadona, con alternativas sugeridas por producto.
- 🤖 **Sugerencias de recetas con IA** — describe los ingredientes que tienes disponibles y tus preferencias, y recibe sugerencias de recetas generadas por Gemini (vía Firebase AI Logic), listas para guardar en tu recetario.
- 📥 **Importar recetas** — desde texto libre, imagen (foto de una receta) o archivo Excel, usando IA para extraer y estructurar los datos automáticamente.
- 💾 **Backup y restauración** — exporta e importa toda tu base de datos (recetas, ingredientes, plan de comidas) para no perder tu información.
- ☁️ **Sincronización en la nube** — al iniciar sesión, tus datos se guardan en Firestore y se sincronizan entre tus dispositivos.
- 🔐 **Inicio de sesión con Google** — autenticación vía Firebase Auth.
- 🌍 **Multi-idioma** — español e inglés.
- 🎨 **Diseño Material 3** — interfaz moderna con tema claro/oscuro y paleta personalizada.

## Stack técnico

| Capa | Tecnología |
|---|---|
| UI | Jetpack Compose, Material 3, Navigation Compose |
| Arquitectura | Clean Architecture (`data` / `domain` / `presentation`) |
| Persistencia | Room (local) + Firestore (sincronización por usuario) |
| Inyección de dependencias | Hilt |
| Concurrencia | Coroutines + Flow |
| Red | Ktor Client |
| Autenticación | Firebase Auth (Google Sign-In) |
| IA | Gemini vía Firebase AI Logic, protegido con App Check (sin claves en el APK) |
| Build | Gradle (AGP 9.2.1), Kotlin |

- **Min SDK:** 24 · **Target/Compile SDK:** 36
- Package: `com.kam666.mealplanner`

## Estructura del proyecto

```
app/src/main/java/com/kam666/mealplanner/
├── data/            # Room (entities, DAOs), repositorios, mappers, APIs remotas (IA, Mercadona)
├── domain/          # Modelos de dominio, contratos de repositorio, casos de uso
├── presentation/    # Pantallas Compose, ViewModels, navegación, tema
└── di/              # Módulos de Hilt
```

## Cómo correr el proyecto

1. Clona el repo y ábrelo en Android Studio.
2. En la [consola de Firebase](https://console.firebase.google.com/) del proyecto:
   - **Firebase AI Logic** → *Get started* → elige **Gemini Developer API** (plan Spark, sin facturación).
   - **Firestore Database** → *Create database* (modo producción). Las reglas están en `firestore.rules`; publícalas con `firebase deploy --only firestore:rules` o pegándolas en la pestaña *Rules*.
   - **App Check** → registra la app Android con **Play Integrity**. En builds de debug, la app escribe un token en Logcat (etiqueta `DebugAppCheckProvider`); añádelo en *App Check → Manage debug tokens*.
3. Sincroniza Gradle y ejecuta sobre un emulador o dispositivo con Android 7.0 (API 24) o superior.

```bash
./gradlew assembleDebug
./gradlew test
```

## Publicar una versión (APK descargable)

Cada vez que se fusiona un PR en `main`, el workflow `Release APK` sube la versión *minor* (v1.0.0 → v1.1.0 → v1.2.0…), compila un APK firmado y lo publica en GitHub Releases. Los cambios que solo tocan archivos `.md` no publican versión. El enlace fijo a la última versión es:

```
https://github.com/kamila1509/MealPlanner/releases/latest/download/MealPlanner.apk
```

**Una sola vez:**

1. Crea un keystore de release (guárdalo bien: sin él no podrás publicar actualizaciones que se instalen encima de la anterior):
   ```bash
   keytool -genkeypair -v -keystore mealplanner-release.jks -alias mealplanner \
     -keyalg RSA -keysize 2048 -validity 10000
   ```
2. En GitHub → *Settings → Secrets and variables → Actions*, añade:
   - `SIGNING_KEYSTORE_BASE64`: salida de `base64 -i mealplanner-release.jks`
   - `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS` (`mealplanner`), `SIGNING_KEY_PASSWORD`
3. Registra la huella SHA-1 del keystore en Firebase (*Configuración del proyecto → Tu app Android → Añadir huella digital*), o el inicio de sesión con Google fallará en el APK de release:
   ```bash
   keytool -list -v -keystore mealplanner-release.jks -alias mealplanner
   ```
   Después vuelve a descargar `google-services.json` y súbelo al repo.

**Cambio de versión mayor (opcional):** crea la etiqueta a mano y las siguientes continúan desde ahí:

```bash
git tag v2.0.0 && git push origin v2.0.0
```

Para firmar en local, crea `keystore.properties` en la raíz (no se versiona) con `storeFile`, `storePassword`, `keyAlias` y `keyPassword`.

> Quien instale el APK tendrá que permitir "instalar apps de origen desconocido" en Android.

## Backend complementario

No hay servidor propio: la app usa directamente servicios de Firebase en el plan gratuito Spark (Auth, Firestore y AI Logic con Gemini). El antiguo backend `mealplanner-api` con Azure Cosmos DB se descartó por coste.
