import 'dart:developer' as developer;

import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_secure_storage/flutter_secure_storage.dart';

import '../config/env.dart';

class SecureStorage {
  SecureStorage(this._storage);

  final FlutterSecureStorage _storage;

  static FlutterSecureStorage defaultInstance() => const FlutterSecureStorage(
        aOptions: AndroidOptions(encryptedSharedPreferences: true),
        iOptions: IOSOptions(accessibility: KeychainAccessibility.first_unlock),
      );

  /// Token guardado, o `null` si no hay o si el almacenamiento cifrado no se
  /// puede leer.
  ///
  /// En Android los datos cifrados pueden quedar ilegibles cuando la llave
  /// del Keystore ya no coincide (reinstalar sobre otra compilación, copia de
  /// seguridad restaurada en otro teléfono…): la lectura lanza
  /// `BadPaddingException`/`AEADBadTagException`. Sin capturarlo, el splash
  /// se cortaba a mitad de `_hydrate` y la app quedaba en el fondo verde
  /// para siempre. Ahora se borra lo ilegible y se sigue sin sesión: la
  /// operaria vuelve a iniciar sesión.
  Future<String?> readToken() async {
    try {
      return await _storage.read(key: Env.tokenStorageKey);
    } catch (e) {
      developer.log('Almacenamiento seguro ilegible, se reinicia: $e',
          name: 'auth.storage', error: e);
      await _resetUnreadable();
      return null;
    }
  }

  Future<bool> hasToken() async {
    final value = await readToken();
    return value != null && value.isNotEmpty;
  }

  /// Si el almacenamiento quedó ilegible, se limpia y se vuelve a intentar.
  Future<void> writeToken(String token) async {
    try {
      await _storage.write(key: Env.tokenStorageKey, value: token);
    } catch (e) {
      developer.log('No se pudo guardar el token, se reinicia: $e',
          name: 'auth.storage', error: e);
      await _resetUnreadable();
      await _storage.write(key: Env.tokenStorageKey, value: token);
    }
  }

  Future<void> clearToken() async {
    try {
      await _storage.delete(key: Env.tokenStorageKey);
    } catch (_) {
      await _resetUnreadable();
    }
  }

  Future<void> clearAll() => _resetUnreadable();

  Future<void> _resetUnreadable() async {
    try {
      await _storage.deleteAll();
    } catch (e) {
      // Si ni siquiera se puede borrar, se sigue igual: la app trata la
      // sesión como inexistente y no se traba.
      developer.log('No se pudo limpiar el almacenamiento seguro: $e',
          name: 'auth.storage', error: e);
    }
  }
}

final secureStorageProvider = Provider<SecureStorage>((ref) {
  return SecureStorage(SecureStorage.defaultInstance());
});
