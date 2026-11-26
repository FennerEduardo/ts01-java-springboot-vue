import { createApp, h } from 'vue';
import { createPinia } from 'pinia';
import SignInPanel from './components/SignInPanel.vue';
import OrderSagaPanel from './components/OrderSagaPanel.vue';

const App = { render: () => [h(SignInPanel), h(OrderSagaPanel)] };

createApp(App).use(createPinia()).mount('#app');
