import { useAvailableTables } from "./api";
import { formatDateDisplay } from "./formatTimeSlot";
import TableCard from "./TableCard";
import AllSlotsModal from "./AllSlotsModal";
import CustomerReservationModal from "./CustomerReservationModal";
import ReservationSuccessModal from "./ReservationSuccessModal";
import useReservationFlow from "./useReservationFlow";
import ListLoader from "../menuPage/ListLoader";

const TablesList = ({ filters }) => {
  const { data: tables, isError, isLoading } = useAvailableTables(filters);
  const displayDate = formatDateDisplay(filters.date);

  const {
    selectedTable,
    reservationData,
    successData,
    openAllSlots,
    closeAllSlots,
    openReservation,
    closeReservation,
    handleReservationSuccess,
    closeSuccess,
    handleEditFromSuccess,
  } = useReservationFlow();

  const handleSlotClick = (table, slot) => {
    openReservation({ ...table, _guests: filters.guests, _date: filters.date }, slot);
  };

  if (isLoading) {
    return (
      <div className='w-full flex-1 flex items-center justify-center mt-[128px]'>
        <ListLoader/>
      </div>
    );
  }

  if (isError || !tables) {
    return <p className='text-body-bold max-w-[1360px] mx-auto mt-[64px]'>Tables not found.</p>;
  }

  return (
    <div className='w-full max-w-[1360px] mx-auto flex flex-col mt-[64px] gap-10'>
      <span className='text-body-bold'>{tables.length} {tables.length === 1 ? 'table' : 'tables'} available</span>

      <div className='grid grid-cols-1 md:grid-cols-2 gap-8'>
        {tables?.map((table, index) => (
          <TableCard
            key={table.tableId}
            table={table}
            index={index}
            displayDate={displayDate}
            onSlotClick={handleSlotClick}
            onShowAll={openAllSlots}
          />
        ))}
      </div>

      <AllSlotsModal
        table={selectedTable}
        displayDate={displayDate}
        onClose={closeAllSlots}
        onSlotClick={handleSlotClick}
      />

      <CustomerReservationModal
        isOpen={!!reservationData}
        onClose={closeReservation}
        data={reservationData}
        onSuccessCallback={handleReservationSuccess}
      />

      <ReservationSuccessModal
        isOpen={!!successData}
        onClose={closeSuccess}
        data={successData}
        onEdit={handleEditFromSuccess}
      />
    </div>
  );
};

export default TablesList;
