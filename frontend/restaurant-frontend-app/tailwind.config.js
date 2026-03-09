/** @type {import('tailwindcss').Config} */
module.exports = {
  content: [
    "./src/**/*.{js,jsx,ts,tsx}",
  ],
  theme: {
    extend: {
      colors: {
        neutral: {
          0: '#FFFFFF',
          100: '#F7F7F7',
          200: '#DADADA',
          400: '#898989',
          600: '#575757',
          900: '#232323',
        },
        green: {
          100: '#E9FFEA',
          200: '#00AD0C',
          300: '#008209',
          400: '#006907',
        },
        blue: {
          100: '#DEE9FF',
          400: '#0E53E9',
        },
        orange: {
          100: '#FFF2D4',
          400: '#FFAE00',
        },
        red: {
          100: '#FCE9ED',
          400: '#B70B0B',
        }
      },
      fontFamily: {
        poppins: ['Poppins', 'sans-serif'],
      },
      fontSize: {
        'h1': ['48px', { lineHeight: '48px', fontWeight: '500' }],
        'h2': ['24px', { lineHeight: '40px', fontWeight: '500' }],
        'h3': ['18px', { lineHeight: '32px', fontWeight: '500' }],
        'block-title': ['14px', { lineHeight: '24px', fontWeight: '300' }],
        'body-bold': ['14px', { lineHeight: '24px', fontWeight: '500' }],
        'body': ['14px', { lineHeight: '24px', fontWeight: '300' }],
        'button': ['14px', { lineHeight: '24px', fontWeight: '700' }],
        'button-light': ['14px', { lineHeight: '24px', fontWeight: '500' }],
        'caption': ['12px', { lineHeight: '16px', fontWeight: '300' }],
        'link': ['12px', { lineHeight: '16px', fontWeight: '700' }],
        'nav': ['20px', { lineHeight: '32px', fontWeight: '500' }],
      },
      boxShadow: {
        'green-blur': '0px 0px 8px 0px rgba(0, 173, 12, 0.2)',
        'neutral-card': '0px 0px 10px 4px rgba(218,218,218,0.7)',
      },
    },
  },
  plugins: [],
}
