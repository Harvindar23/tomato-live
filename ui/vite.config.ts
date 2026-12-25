import { defineConfig } from 'vite'

export default defineConfig({
  base: '/demo/',
  server: {
    proxy: Object.fromEntries(['/api', '/docs', '/swagger-ui', '/v3/api-docs']
      .map(path => [path, 'http://127.0.0.1:8080'])),
  },
})
