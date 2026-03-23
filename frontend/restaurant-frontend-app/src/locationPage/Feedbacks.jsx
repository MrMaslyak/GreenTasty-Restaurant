import { useState } from "react";
import SortDropdown from "./SortDropdown";
import paginationArrow from './paginationArrow.svg';
import star from './star.svg';
import anonymous from './anonymousAvatar.svg';
import { useFeedbacks } from "./api";
import ListLoader from "../menuPage/ListLoader";

const Feedbacks = ({ locationId }) => {
  const [queryParams, setQueryParams] = useState({
    type: "SERVICE_QUALITY",
    page: 0,
    size: 4,
    sort: 'date,desc'
  });

  const sortOptions = [
    { label: 'Top rated first', value: 'rate,desc' },
    { label: 'Low rated first', value: 'rate,asc' },
    { label: 'Newest first', value: 'date,desc' },
    { label: 'Oldest first', value: 'date,asc' }
  ];

  const updateParams = (newParams) => {
    setQueryParams((prev) => ({ ...prev, ...newParams }));
  };

  const cleanParams = Object.fromEntries(
    Object.entries(queryParams).filter(([_, value]) => value !== null && value !== "")
  );

  const { data, isError, isLoading } = useFeedbacks(locationId, cleanParams);

  const formatDate = (dateString) => {
    if (!dateString) return "";
    const options = { month: "short", day: "numeric", year: "numeric" };
    return new Date(dateString).toLocaleDateString("en-US", options);
  };

  return (
    <div className='flex flex-col justify-center gap-10'>
      <h2 className='text-h2'>Customer Reviews</h2>

      <div className='flex flex-col justify-center gap-6'>

        <div className='flex items-center justify-between w-full'>

          <div className='flex items-center gap-4 border-b border-neutral-200'>
            <button
              onClick={() => updateParams({ type: 'SERVICE_QUALITY', page: 0 })}
              className={queryParams.type === 'SERVICE_QUALITY' ? 'text-h3 text-green-200 border-b border-green-200 py-2 hover:text-green-200' : 'text-h3 text-neutral-900 py-2 hover:text-green-200'}
            >
              Service
            </button>
            <button
              onClick={() => updateParams({ type: 'CUISINE_EXPERIENCE', page: 0 })}
              className={queryParams.type === 'CUISINE_EXPERIENCE' ? 'text-h3 text-green-200 border-b border-green-200 py-2 hover:text-green-200' : 'text-h3 text-neutral-900 py-2 hover:text-green-200'}
            >
              Cuisine experience
            </button>

          </div>

          <div className='flex items-center gap-4'>
            <span className='text-body-bold'>Sort by:</span>
            <SortDropdown
              options={sortOptions}
              value={queryParams.sort}
              onChange={(val) => updateParams({ sort: val || null, page: 0 })}
              width='w-[147px]'
            />
          </div>

        </div>

        {isLoading && (
          <ListLoader height='min-h-[380px]'/>
        )}

        {isError && (
          <h2 className='h-[324px] text-body-bold pt-5'>Error loading feedbacks.</h2>
        )}

        {!isError && !isLoading && (
          <div className='flex flex-col items-center justify-center gap-6 w-full'>

            <div className='grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-8 h-[324px]'>
              {data?.content?.map((feedback) => (
                <div
                  key={feedback.id}
                  className='flex flex-col items-center w-[316px] h-[324px] rounded-[24px] bg-neutral-0 shadow-[0px_0px_10px_4px_rgba(218,218,218,0.7)]'>
                  <div className='flex gap-[13px] p-6 w-full'>
                    <img src={feedback.userAvatarUrl || anonymous} alt="Customer Avatar" className='object-cover rounded-full w-[60px] h-[60px]'/>

                    <div className='flex gap-4'>
                      <div className='flex flex-col gap-[7px]'>
                        <span className='text-body-bold'>{feedback.userName || 'Anonymous'}</span>
                        <span className='text-caption text-neutral-400'>{formatDate(feedback.date)}</span>
                      </div>

                      <div className='flex gap-1'>
                        {Array.from({length: 5}).map((_, index) => (
                          <img
                            key={index}
                            src={star}
                            alt="Star Icon"
                            className={`w-4 h-4 ${index < feedback.rate ? '' : 'opacity-30'}`}
                          />
                        ))}
                      </div>
                    </div>

                  </div>

                  <div className='p-6 pt-0 w-full flex items-center justify-center gap-2'>
                    <p className='text-body'>
                      {feedback.comment || 'No comment provided.'}
                    </p>
                  </div>
                </div>
              ))}
            </div>

            {data?.totalPages > 1 && (
              <div className='flex items-center justify-center gap-2'>
                {Array.from({length: data.totalPages}).map((_, index) => (
                  <button
                    key={index}
                    onClick={() => updateParams({ page: index })}
                    className={`text-body border-b-2 pb-1 w-7 ${queryParams.page === index ? 'border-green-200' : 'border-transparent'}`}
                  >
                    {index + 1}
                  </button>
                ))}

                <button
                  onClick={() => updateParams({ page: Math.min(queryParams.page + 1, data.totalPages - 1) })}
                  disabled={data.last}
                  className={data.last ? 'opacity-50 cursor-not-allowed' : ''}
                >
                  <img src={paginationArrow} alt="Pagination Arrow"/>
                </button>
              </div>
            )}

          </div>
        )}

      </div>
    </div>
  );
};

export default Feedbacks;
