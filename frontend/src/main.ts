/**
 * フロントエンドアプリケーションのエントリポイント。
 * Vue アプリの初期化、未捕捉エラーの一括ハンドリング設定、ルーター適用を行う。
 */
import { createApp } from 'vue'
import App from './App.vue'
import { handleGlobalError } from './composables/useAppState'
import router from './router'
import './style.css'

const app = createApp(App)

// コンポーネントのイベント・ライフサイクル内で未捕捉のエラーを一括で吸い取る（フロント版 GlobalExceptionHandler）
// これにより、各画面コンポーネント側で毎回 try / catch を書かなくてもエラー通知が行われる
app.config.errorHandler = (err) => {
  handleGlobalError(err)
}

// Vue の管理外（非同期 Promise など）で未処理のまま reject されたエラーも一括で捕捉する
window.addEventListener('unhandledrejection', (event) => {
  event.preventDefault()
  handleGlobalError(event.reason)
})

app.use(router).mount('#app')
