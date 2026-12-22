import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { BrowserRouter } from 'react-router'
import App from './App.jsx'
import { AuthProvider } from './auth.jsx'
import { ProfilePeekProvider } from './components/ProfilePeek.jsx'
import { ToastProvider } from './components/Toast.jsx'
import { registerServiceWorker } from './push.js'
import './styles.css'

registerServiceWorker()

createRoot(document.getElementById('root')).render(
  <StrictMode>
    <BrowserRouter>
      <ToastProvider>
        <AuthProvider>
          <ProfilePeekProvider>
            <App />
          </ProfilePeekProvider>
        </AuthProvider>
      </ToastProvider>
    </BrowserRouter>
  </StrictMode>,
)
