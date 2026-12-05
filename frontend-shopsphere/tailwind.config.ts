import type { Config } from 'tailwindcss';
import forms from '@tailwindcss/forms';

export default {
  content: ['./index.html', './src/**/*.{ts,tsx}'],
  theme: { extend: { colors: { ink: '#262b22', moss: '#536a48', oat: '#f8f7f4' }, fontFamily: { display: ['Playfair Display', 'Georgia', 'serif'], sans: ['DM Sans', 'sans-serif'] } } },
  plugins: [forms],
} satisfies Config;
