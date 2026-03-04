import React from 'react';
import { Outlet } from 'react-router-dom';
import Header from "./header";

const MainLayout = () => {
  return (
    <>
      <Header />
      <main className="pt-[72px]">
        <Outlet />
      </main>
    </>
  );
};

export default MainLayout;
