import { createContext, useContext, useState, useRef } from 'react';

const AlertContext = createContext();

export const AlertProvider = ({ children }) => {
  const [alert, setAlert] = useState({ isOpen: false, type: 'success', message: '' });

  const timeoutRef = useRef(null);

  const closeAlert = () => {
    setAlert((prev) => ({ ...prev, isOpen: false }));
  };

  const showAlert = (message, type = 'success') => {
    if (timeoutRef.current) {
      clearTimeout(timeoutRef.current);
    }

    setAlert({ isOpen: true, message, type });

    timeoutRef.current = setTimeout(() => {
      closeAlert();
      timeoutRef.current = null;
    }, 7000);
  };

  return (
    <AlertContext.Provider value={{ alert, showAlert, closeAlert }}>
      {children}
    </AlertContext.Provider>
  );
};

export const useAlert = () => useContext(AlertContext);
