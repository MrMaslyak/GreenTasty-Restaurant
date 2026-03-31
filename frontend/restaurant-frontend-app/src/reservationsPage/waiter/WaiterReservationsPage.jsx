import { useState } from "react";
import Filters from "./Filters";
import WaiterReservationCard from "./WaiterReservationCard";
import WaiterReservationModal from "./WaiterReservationModal";
import { formatDateDisplay } from "../../bookTablePage/formatTimeSlot";
import { useReservations } from "../api";
import ListLoader from "../../menuPage/ListLoader";
import useReservationActions from "../useReservationActions";
import GreenHeaderPageTemplate from "../GreenHeaderPageTemplate";

const WaiterReservationsPage = () => {
  const [isModalOpen, setIsModalOpen] = useState(false);

  const now = new Date();
  const currentDate = new Date(now.getTime() - now.getTimezoneOffset() * 60000).toISOString().split('T')[0];

  const defaultFilters = {
    date: currentDate,
    time: null,
    tableNumber: null,
  };

  const [formFilters, setFormFilters] = useState(defaultFilters);
  const [appliedFilters, setAppliedFilters] = useState(defaultFilters);

  const { data = [], isLoading, isError } = useReservations(appliedFilters);

  const { editingReservation, handleEdit, closeEdit } = useReservationActions();

  const handleApplyFilters = () => {
    setAppliedFilters(formFilters);
  };

  if (isError) {
    return (
      <GreenHeaderPageTemplate>
        <div className='w-full flex-1 flex items-center justify-center mt-10'>
          <div className='text-center'>
            <h3 className='text-h3 text-red-500'>Oops, something went wrong.</h3>
            <span className='text-body'>Server is taking too long to respond. Please try again later.</span>
          </div>
        </div>
      </GreenHeaderPageTemplate>
    );
  }

  return (
    <GreenHeaderPageTemplate>
      <div className='flex flex-col w-full max-w-[1360px] mx-auto mt-10 gap-8'>
        <Filters
          filters={formFilters}
          setFilters={setFormFilters}
          onApply={handleApplyFilters}
        />

        {isLoading ? (
          <div className='w-full flex-1 flex items-center justify-center mt-10'>
            <ListLoader/>
          </div>
        ) : (
          <>
            <div className='flex items-center justify-between w-full'>
              <h3 className='text-h3'>You have {data.length} reservation{data.length !== 1 ? 's ' : ' '}
                for {formatDateDisplay(appliedFilters.date)}</h3>
              <button
                onClick={() => setIsModalOpen(true)}
                className='h-[56px] w-[205px] rounded-[8px] bg-green-200 text-button hover:bg-green-300 text-neutral-0'
              >
                Create New Reservation
              </button>
            </div>

            <div className='w-full grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-8'>
              {data.map((item, index) => (
                <WaiterReservationCard
                  key={item?.id || index}
                  item={item}
                  onEdit={() => handleEdit(item)}
                />
              ))}
            </div>
          </>
        )}

        <WaiterReservationModal
          isOpen={isModalOpen || !!editingReservation}
          onClose={() => {
            setIsModalOpen(false);
            if (editingReservation) closeEdit();
          }}
          date={currentDate}
          editData={editingReservation}
        />
      </div>
    </GreenHeaderPageTemplate>
  );
};

export default WaiterReservationsPage;
