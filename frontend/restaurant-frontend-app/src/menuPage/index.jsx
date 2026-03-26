import { Link } from "react-router-dom";
import arrow from "../locationPage/arrow.svg";
import bgImage from "../homepage/background.jpg";
import MenuFilters from "./MenuFilters";
import MenuList from "./MenuList";
import { useState } from "react";

const MenuPage = () => {
  const [queryParams, setQueryParams] = useState({
    dishType: "APPETIZER",
    sort: 'calories'
  });

  const updateParams = (newParams) => {
    setQueryParams((prev) => ({ ...prev, ...newParams }));
  };

  const cleanParams = Object.fromEntries(
    Object.entries(queryParams).filter(([_, value]) => value !== null && value !== "")
  );

  return (
    <>
      <div className='mt-[10px] w-full max-w-[1360px] mx-auto flex items-center gap-2'>
        <Link to='/' className='text-body text-neutral-600 hover:text-neutral-900'>Main page</Link>
        <img src={arrow} alt="Arrow Icon"/>
        <span className='text-body-bold'>Menu</span>
      </div>

      <div
        className="mt-[30px] w-full h-[404px] bg-cover bg-center relative"
        style={{ backgroundImage: `url(${bgImage})` }}
      >
        <div className="absolute inset-0 bg-[rgba(35,30,34,0.8)]"/>

        <div className='absolute inset-x-0 top-1/2 -translate-y-1/2 z-10 w-full max-w-[1360px] mx-auto flex flex-col gap-[22px]'>
          <h2 className='w-full text-h2 text-green-200'>Green & Tasty Restaurants </h2>
          <h1 className='text-h1 text-green-200'>Menu</h1>
        </div>
      </div>

      <div className='mt-[64px] w-full max-w-[1360px] mx-auto flex flex-col gap-10'>
        <MenuFilters queryParams={queryParams} updateParams={updateParams}/>
        <MenuList queryParams={queryParams} />
      </div>
    </>
  );
};

export default MenuPage;
