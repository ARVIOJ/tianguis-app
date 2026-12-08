export const environment = {
  production: true,
  /**
   * Ruta relativa, no `http://localhost:8080`: así la app funciona igual
   * abierta en la laptop, desde el celular por IP de red o detrás de un
   * túnel, sin recompilar. Quien resuelve `/api` es nginx, que hace de
   * proxy al contenedor del API (ver nginx.conf). De paso desaparece el
   * CORS: todo queda en el mismo origen.
   */
  baseService: '/api/v1',
};
