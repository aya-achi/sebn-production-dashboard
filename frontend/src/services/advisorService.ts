import { API_BASE_URL, API_ERROR_MESSAGE, ApiError } from "./api";

export interface AdvisorRequest {
  question: string;
}

export interface AdvisorResponse {
  answer: string;
  advisorType: string;
  references: string[];
  confidence: string;
}

export async function askAdvisor(request: AdvisorRequest): Promise<AdvisorResponse> {
  const url = `${API_BASE_URL}/advisor/ask`;

  let response: Response;
  try {
    response = await fetch(url, {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
      },
      body: JSON.stringify(request),
    });
  } catch {
    throw new ApiError(API_ERROR_MESSAGE);
  }

  if (!response.ok) {
    throw new ApiError(API_ERROR_MESSAGE, response.status);
  }

  return response.json() as Promise<AdvisorResponse>;
}
