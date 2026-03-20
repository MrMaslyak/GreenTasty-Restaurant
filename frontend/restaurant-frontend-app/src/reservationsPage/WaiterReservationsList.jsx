import { useState } from "react";
import Filters from "./Filters";
import WaiterReservationCard from "./WaiterReservationCard";
import WaiterReservationModal from "./WaiterReservationModal";

const WaiterReservationsList = ({ reservations = Array.from({ length: 6 }) }) => {
  const [isModalOpen, setIsModalOpen] = useState(false);

  return (
    <div className='flex flex-col w-full max-w-[1360px] mx-auto mt-10 gap-8'>
      <Filters />

      <div className='flex items-center justify-between w-full'>
        <h3 className='text-h3'>You have 6 reservations for Oct 12, 2024, 10:30 a.m</h3>
        <button
          onClick={() => setIsModalOpen(true)}
          className='h-[56px] w-[205px] rounded-[8px] bg-green-200 text-button hover:bg-green-300 text-neutral-0'
        >
          Create New Reservation
        </button>
      </div>

      <div className='w-full grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-8'>
        {reservations.map((item, index) => (
          <WaiterReservationCard key={item?.id || index} reservation={item} />
        ))}
      </div>

      <WaiterReservationModal
        isOpen={isModalOpen}
        onClose={() => setIsModalOpen(false)}
      />
    </div>
  );
};

export default WaiterReservationsList;
