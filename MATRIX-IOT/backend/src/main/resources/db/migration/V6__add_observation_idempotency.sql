CREATE UNIQUE INDEX uq_device_observations_device_window_dataset
ON device_observations (
    device_id,
    window_start,
    source_dataset
);