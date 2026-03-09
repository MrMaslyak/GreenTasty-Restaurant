import locIcon from '../homepage/location.svg';
import greenTime from './icons/greenTime.svg';
import greenPlus from './icons/greenPlus.svg';
import close from './icons/close.svg';
import { useAvailableTables } from "./api";
import { formatDateDisplay, formatTime } from "./formatTime";
import { useState } from "react";
import Modal from "../modal";

const TablesList = ({ filters }) => {
  const { data: tables, isError, isLoading } = useAvailableTables(filters);

  const [selectedTable, setSelectedTable] = useState(null);
  const displayDate = formatDateDisplay(filters.date);

  const closeModal = () => setSelectedTable(null);

  if (isLoading) return <p className='text-body-bold max-w-[1360px] mx-auto mt-[64px]'>Loading tables...</p>;
  if (isError || !tables) return <p className='text-body-bold max-w-[1360px] mx-auto mt-[64px]'>Tables not found.</p>;

  return (
    <div className='w-full max-w-[1360px] mx-auto flex flex-col mt-[64px] gap-10'>
      <span className='text-body-bold'>{tables.length} {tables.length === 1 ? 'table' : 'tables'} available</span>

      <div className='grid grid-cols-1 md:grid-cols-2 gap-8'>
        {tables?.map((table) => (
          <div key={table.tableId} className='flex items-center w-[664px]'>
            <img src={table.locationImgUrl} alt="Location"
                 className='object-cover w-[200px] h-[300px] rounded-l-[24px] shadow-neutral-card'/>

            <div className='w-full h-[300px] bg-neutral-0 flex flex-col p-6 gap-4 rounded-r-[24px] shadow-neutral-card'>
              <div className='flex items-center w-full justify-between'>
                <div className='flex items-center gap-2 w-[174px]'>
                  <img src={locIcon} alt="Location Icon"/>
                  <span className='text-body-bold'>{table.locationAddress}</span>
                </div>

                <span className='text-body-bold'>Table {table.tableId.charAt(table.tableId.length - 1)}</span>
              </div>

              <div className='w-[326px]'>
                <span className='text-body-bold'>Table seating capacity: {table.capacity} people</span>
              </div>

              <div className='w-[416px] flex flex-col gap-3'>
                <span className='text-body-bold text-nowrap'>{table.availableSlots.length} slots available for {displayDate}:</span>

                <div className='w-full grid grid-cols-1 md:grid-cols-2 gap-2'>
                  {table.availableSlots.slice(0, 5).map((slot) => (
                    <div key={slot} className='w-[208px] flex items-center gap-2 p-2 border border-green-200 rounded-[8px]'>
                      <div className='flex items-center gap-2'>
                        <img src={greenTime} alt="Time Icon"/>
                        <span className='text-body-bold'>{formatTime(slot)}</span>
                      </div>
                    </div>
                  ))}

                  {table.availableSlots.length > 5 && (
                    <button
                      onClick={() => setSelectedTable(table)}
                      className='flex items-center'
                    >
                      <div className='flex items-center gap-2 p-2 border border-green-200 rounded-[8px] hover:bg-green-100'>
                        <img src={greenPlus} alt="Plus Icon"/>
                        <span className='text-body-bold text-nowrap'>Show all</span>
                      </div>
                    </button>
                  )}
                </div>
              </div>
            </div>
          </div>
        ))}
      </div>

      <Modal isOpen={!!selectedTable} onClose={closeModal}>
        {selectedTable && (
          <div className='flex flex-col p-6 gap-[40px]'>
            <div className='w-full flex flex-col gap-4'>
              <div className='flex items-center justify-between w-full'>
                <h2 className='text-h2'>Available slots</h2>
                <button onClick={closeModal}>
                  <img src={close} alt="Close Button"/>
                </button>
              </div>

              <div className='text-body'>
                <span>There are </span>
                <span className='text-body-bold'>{selectedTable.availableSlots.length} slots</span>
                <span> available at </span>
                <span className='text-body-bold'>
                  {selectedTable.locationAddress}, Table {selectedTable.tableId.charAt(selectedTable.tableId.length - 1)},
                </span><br/>
                <span>for </span>
                <span className='text-body-bold'>{displayDate}</span>
              </div>
            </div>

            <div className='grid grid-cols-2 gap-2 max-h-[400px] overflow-y-auto custom-scrollbar pr-2'>
              {selectedTable.availableSlots.map((slot) => (
                <div key={slot} className='w-[208px] flex items-center gap-2 p-2 border border-green-200 rounded-[8px]'>
                  <div className='flex items-center gap-2'>
                    <img src={greenTime} alt="Time Icon"/>
                    <span className='text-body-bold'>{formatTime(slot)}</span>
                  </div>
                </div>
              ))}
            </div>
          </div>
        )}
      </Modal>
    </div>
  );
};

export default TablesList;
