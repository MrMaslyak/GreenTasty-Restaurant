import bgImage from "../homepage/background.jpg";
import ReservationForm from "./ReservationForm";
import TablesList from "./TablesList";
import {useState} from "react";

const BookTablePage = () => {
  const currentDate = new Date().toISOString().split('T')[0];

  const [appliedFilters, setAppliedFilters] = useState({
    date: currentDate,
    guests: 1,
  });

  return (
    <div className="min-h-screen w-full bg-neutral-100">
      <div
        className="w-full h-[404px] bg-cover bg-center relative"
        style={{backgroundImage: `url(${bgImage})`}}
      >
        <div className="absolute inset-0 bg-[rgba(35,30,34,0.8)]" />

        <div className='relative top-[99px] z-10 w-full max-w-[1360px] mx-auto flex flex-col gap-[22px]'>
          <h2 className='w-full text-h2 text-green-200'>Green & Tasty Restaurants </h2>

          <div className='w-full flex flex-col gap-10'>
            <h1 className='w-full text-h1 text-green-200'>Book a Table</h1>

            <ReservationForm onSearch={setAppliedFilters} />
          </div>
        </div>
      </div>

      <TablesList filters={appliedFilters} />
    </div>
  );
};

export default BookTablePage;
