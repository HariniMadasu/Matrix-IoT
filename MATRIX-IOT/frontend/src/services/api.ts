// TypeScript module will be implemented during frontend development.


import axios from "axios";

const api = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || "http://localhost:8080",
  headers: {
    "Content-Type": "application/json",
  },
  timeout: 30000,
});

export default api;

export interface Device {
  id: number;
  deviceName?: string;
  deviceType?: string;
  ipAddress?: string;
  status?: string;
  [key: string]: unknown;
}

export interface NetworkConnection {
  sourceDeviceId: number;
  sourceIp: string;
  destinationDeviceId: number;
  destinationIp: string;
  protocol: string;
  packets: number;
  bytes: number;
  flowCount: number;
  lastSeen: string | null;
}

export const networkApi = {
  async getDevices(): Promise<Device[]> {
    const response = await api.get<Device[]>("/api/devices");
    return response.data;
  },

  async getDeviceConnections(
    deviceId: number
  ): Promise<NetworkConnection[]> {
    const response = await api.get<NetworkConnection[]>(
      `/api/network-communications/device/${deviceId}`
    );
    return response.data;
  },
};
