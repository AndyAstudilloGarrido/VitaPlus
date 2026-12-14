# 👵📱 Vita+ : Asistencia Inteligente y Rastreo GPS para Adultos Mayores

**Vita+** es una aplicación móvil desarrollada en Android (Java) diseñada específicamente para asistir a adultos mayores en su movilidad, geolocalización y recordatorios de salud, permitiendo al mismo tiempo a sus familiares o cuidadores realizar un monitoreo en tiempo real con alertas de emergencia y geocercas.

---

## 🚀 Características Principales

1. **Interfaz Accesible para Adultos Mayores (*Senior-Centric*):**
   - Botones grandes de alto contraste.
   - Asistente de voz integrado (*TextToSpeech*) que anuncia acciones y confirmaciones.
   - **Comandos de Voz:** Botón de micrófono para dictar comandos *"Ir a casa"*, *"Ayuda"* o *"Llamar"*.
2. **Navegación Asistida a Casa:**
   - Visualización de ruta peatonal paso a paso por calles y esquinas (*OSRM / OpenStreetMap*).
   - Enlace directo a la navegación por voz giro a giro de Google Maps.
   - Opción para cancelar y limpiar el guiado de ruta con un toque.
3. **Sistema de Emergencias SOS y Detección de Caídas:**
   - Botón rojo de SOS instantáneo con llamada directa al cuidador.
   - **Detección Automática de Caídas:** Monitoreo por acelerómetro ($>2.8G$) con cuenta regresiva de 10 segundos, alarma sonora y voz sintética.
   - Atajo de demostración para presentaciones: Mantener presionado el saludo superior (*"¡Hola, Abuelo Juan!"*) por 2 segundos.
4. **Panel de Monitoreo para Cuidadores:**
   - Mapa en tiempo real con marcadores personalizados (Abuelo, Cuidador y Casa).
   - Geocerca de Zona Segura (250m) con alertas automáticas.
   - Servicio en segundo plano para notificar batería baja ($\le 15\%$), salidas de zona segura e inactividad ($>3$ horas).
5. **Pastillero y Recordatorios de Salud:**
   - Creación de recordatorios de medicamentos por parte del cuidador con selector de hora.
   - Anuncio automático por voz y tarjeta gigante *"YA LA TOMÉ"* en el celular del abuelo.
6. **Sincronización en la Nube 100% Gratuita:**
   - Sincronización instantánea entre dispositivos mediante **Firebase Realtime Database** y relé HTTP en tiempo real.

---

## 📖 Guía de Uso

### 1️⃣ Primer Inicio y Registro de Cuentas
1. Al abrir la app por primera vez, verás la pantalla de **Inicio de Sesión / Registro**.
2. **Rol Adulto Mayor:**
   - Regístrate seleccionando el rol **Persona Mayor (Abuelo)**.
   - La app te asignará automáticamente un **Código de Vinculación** (ej. `VITA-101`).
3. **Rol Cuidador:**
   - En otro dispositivo (o emulador), regístrate seleccionando el rol **Cuidador**.
   - Ingresa el mismo **Código de Vinculación** (`VITA-101`) para vincular ambos teléfonos.

---

### 👵 2️⃣ Guía para el Adulto Mayor (SeniorMainActivity)
* **Ir a Casa:** Toca el botón verde **"IR A CASA"**. Si el cuidador ya fijó la ubicación del hogar, la app trazará la ruta en el mapa y abrirá la navegación de Google Maps. Puedes cancelar el guiado tocando el banner superior.
* **Comandos de Voz:** Toca el botón **"🎙️ HABLAR CON VITA+"** y di *"Ir a casa"*, *"Ayuda"* o *"Llamar"*.
* **Pedir Ayuda (SOS):** Toca el botón rojo **"SOS"** en caso de emergencia para enviar un aviso inmediato al cuidador.
* **Pastillero:** A la hora programada por tu cuidador, el teléfono te hablará indicando el medicamento y podrás presionar **"YA LA TOMÉ"**.

---

### 🧑‍⚕️ 3️⃣ Guía para el Cuidador (CaregiverMainActivity)
* **Mapa en Tiempo Real:** Visualiza la ubicación en vivo del abuelo, tu posición y la ubicación de Casa con su círculo de Zona Segura (250m).
* **Fijar Casa:** Toca el botón **"Fijar Casa"** para establecer la dirección del hogar mediante tu ubicación actual GPS o búsqueda por texto.
* **Pastillero y Recordatorios:** Toca **"💊 PASTILLERO Y RECORDATORIOS"** para agregar nuevos medicamentos con su hora correspondiente.
* **Atención de Emergencias:** Si el abuelo presiona SOS o se activa la detección de caídas, tu celular sonará con una alarma y mostrará un banner rojo intermitente. Toca el banner para atender y apagar la alarma.

---

## 🛠️ Cómo Probar con un Solo Celular Físico
1. Instala la app en tu **celular físico** e inicia sesión como **Adulto Mayor**.
2. En tu computadora con **Android Studio**, abre un **Emulador Android** e inicia sesión como **Cuidador** usando el mismo código (`VITA-101`).
3. Podrás probar en tiempo real el rastreo GPS, los cambios de batería y las alertas SOS bidireccionales.

---

## 🛠️ Tecnologías Utilizadas
- **Lenguaje:** 100% Java
- **UI / UX:** Material Design 3, Alta Contraste, TextToSpeech & SpeechRecognizer
- **Mapas:** OpenStreetMap (*osmdroid*) con tiles optimizados y marcadores vectoriales personalizados.
- **Geolocalización:** FusedLocationProviderClient & Foreground Services.
- **Sincronización:** Firebase Realtime Database.
- **Sensores:** Sensor.TYPE_ACCELEROMETER para detección de caídas.
